package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.logic.MagmaCoreSolver;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;

/**
 * Magma Core controller: owns the 5x5x5..9x9x7 shell simulation.
 * Five tanks (water + superheated steam at 64,000 mB, blaze fuel / coolant /
 * catalyst oil at 16,000 mB) and four forge slots (three inputs, one output).
 * The shell is revalidated on a 10-tick debounce after neighbour changes and
 * periodically every 40 ticks; an unloaded chunk freezes the core instead of
 * breaking it. Heat at the limit for {@link MagmaCoreSolver#SCRAM_TICKS}
 * ticks scrams (stop + cooldown, never an explosion).
 */
public class MagmaCoreBlockEntity extends BlockEntity implements IMoltaMachine {
    public static final int WATER_CAPACITY_MB = 64_000;
    public static final int STEAM_CAPACITY_MB = 64_000;
    public static final int BLAZE_CAPACITY_MB = 16_000;
    public static final int COOLANT_CAPACITY_MB = 16_000;
    public static final int CATALYST_CAPACITY_MB = 16_000;

    public static final int FORGE_BASE_TICKS = 200;

    public static final int STATE_INVALID = 0;
    public static final int STATE_VALID = 1;
    public static final int STATE_SUSPENDED = 2;
    public static final int STATE_SCRAM = 3;

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot < 0 || slot > 2) {
                return false;
            }
            if (level == null) {
                return true;
            }
            var recipes = level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get());
            if (recipes.isEmpty()) {
                return true;
            }
            for (RecipeHolder<CoreForgingRecipe> holder : recipes) {
                for (Ingredient ingredient : holder.value().getIngredients()) {
                    if (ingredient.test(stack)) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final FluidTank waterTank = new FluidTank(WATER_CAPACITY_MB,
            stack -> com.kuronami.molta.machine.BoilerWater.isBoilerWater(stack));
    private final FluidTank steamTank = tank(STEAM_CAPACITY_MB, null);
    private final FluidTank blazeTank = tank(BLAZE_CAPACITY_MB, ModFluids.BLAZE_FUEL.get());
    private final FluidTank coolantTank = tank(COOLANT_CAPACITY_MB, ModFluids.COOLANT_FLUID.get());
    private final FluidTank catalystTank = tank(CATALYST_CAPACITY_MB, ModFluids.CATALYST_OIL.get());
    private final IFluidHandler externalHandler = new CoreHandler();

    private BlockPos origin;
    private int extX;
    private int extY;
    private int extZ;
    private MagmaCoreSolver.State solverState;
    private boolean formed;
    private boolean suspended;
    private boolean openTower;
    private boolean dirty;
    private int dirtyAtTick;
    private int tickCount;
    private boolean active;
    private int forgeProgress;
    private int forgeDuration = FORGE_BASE_TICKS;
    @Nullable
    private ResourceLocation lastForgeRecipeId;
    private int lastBonus;
    private long lastSteamMilliPerTick;
    private long waterAccumMilli;
    private boolean lastSyncedFormed;
    private boolean lastSyncedActive;
    private boolean lastSyncedOpenTower;
    private int lastSyncedTempK = -1;
    private int lastSyncTick = -100;
    private int clientRenderTempK = 300;

    public MagmaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), pos, state);
        steamTank.setValidator(stack -> stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    }

    private FluidTank tank(int capacity, net.minecraft.world.level.material.Fluid fluid) {
        return new FluidTank(capacity, stack -> fluid == null || stack.getFluid() == fluid) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    // ------------------------------------------------------------------ API

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getBlazeTank() {
        return blazeTank;
    }

    public FluidTank getCoolantTank() {
        return coolantTank;
    }

    public FluidTank getCatalystTank() {
        return catalystTank;
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
    }

    public int getBlazeAmount() {
        return blazeTank.getFluidAmount();
    }

    public int getCoolantAmount() {
        return coolantTank.getFluidAmount();
    }

    public int getCatalystAmount() {
        return catalystTank.getFluidAmount();
    }

    @Nullable
    public MagmaCoreSolver.State getSolverState() {
        return solverState;
    }

    @Nullable
    public BlockPos getOrigin() {
        return origin;
    }

    public int getExtX() {
        return extX;
    }

    public int getExtY() {
        return extY;
    }

    public int getExtZ() {
        return extZ;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isValidStructure() {
        return formed && !suspended;
    }

    public boolean isSuspended() {
        return suspended;
    }

    /** True when the formed shell has at least one open side-wall window cell. */
    public boolean isOpenTower() {
        return openTower;
    }

    public boolean isScrammed() {
        return solverState != null && solverState.scrammed();
    }

    public int stateCode() {
        if (suspended) {
            return STATE_SUSPENDED;
        }
        if (!formed || solverState == null) {
            return STATE_INVALID;
        }
        return solverState.scrammed() ? STATE_SCRAM : STATE_VALID;
    }

    public int getMaxTempK() {
        return solverState != null ? MagmaCoreSolver.cellTempK(solverState.maxHeat()) : clientRenderTempK;
    }

    public int getMaxRodHeat() {
        return solverState != null ? solverState.maxRodHeat() : 0;
    }

    public int getLastSteamPerTickMb() {
        return (int) (lastSteamMilliPerTick / 1000);
    }

    public int getForgeProgress() {
        return forgeProgress;
    }

    public int getForgeDuration() {
        return forgeDuration;
    }

    /** Heat at/above the warning band drives the comparator to 12..15. */
    public int comparatorOutput() {
        if (!formed || solverState == null || suspended) {
            return 0;
        }
        int heat = solverState.maxHeat();
        if (heat < MagmaCoreSolver.WARN_HEAT) {
            return 0;
        }
        int signal = 12 + (heat - MagmaCoreSolver.WARN_HEAT) * 3
                / Math.max(1, MagmaCoreSolver.MAX_HEAT - MagmaCoreSolver.WARN_HEAT);
        return Math.max(12, Math.min(15, signal));
    }

    public void markDirty() {
        dirty = true;
        dirtyAtTick = tickCount;
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public float fillRatio() {
        float steam = (float) steamTank.getFluidAmount() / STEAM_CAPACITY_MB;
        float heat = solverState != null
                ? (float) solverState.maxHeat() / MagmaCoreSolver.MAX_HEAT : 0.0F;
        return Math.max(0.0F, Math.min(1.0F, Math.max(steam, heat)));
    }

    @Override
    public IFluidHandler externalFluidHandler() {
        return externalHandler;
    }

    @Override
    public net.neoforged.neoforge.items.IItemHandler externalItemHandler() {
        return null;
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        dropContents(level, pos);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player p) {
                return new MagmaCoreMenu(windowId, playerInventory, MagmaCoreBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    // ------------------------------------------------------------- ticking

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        tickCount++;
        // Evaporate any liquid that seeped into the core interior BEFORE the
        // shell is revalidated, so an open tower is never torn down by water.
        if (formed && tickCount % 5 == 0) {
            evaporateInteriorLiquids(serverLevel);
        }
        if (dirty && tickCount - dirtyAtTick >= 10) {
            dirty = false;
            rescan(serverLevel);
        } else if (tickCount % 40 == 0) {
            rescan(serverLevel);
        }
        if (!formed || suspended || solverState == null) {
            active = false;
            syncLitState(serverLevel);
            return;
        }

        MagmaCoreSolver.Inputs inputs = new MagmaCoreSolver.Inputs(
                blazeTank.getFluidAmount() > 0,
                waterTank.getFluidAmount() > 0,
                coolantTank.getFluidAmount() > 0,
                catalystTank.getFluidAmount() > 0);
        boolean scramEnabled = MoltaConfig.magmaCoreScramEnabled();
        if (!scramEnabled) {
            solverState.overheatTicks = 0;
            solverState.scramCooldownTicks = 0;
        }
        MagmaCoreSolver.TickStats stats = MagmaCoreSolver.tick(solverState, inputs);
        if (!scramEnabled) {
            solverState.overheatTicks = 0;
            solverState.scramCooldownTicks = 0;
        }
        lastBonus = stats.catalystBonusCount();
        lastSteamMilliPerTick = stats.steamMilli();

        drain(blazeTank, stats.fuelMb());
        drain(coolantTank, stats.coolantMb());
        drain(catalystTank, stats.catalystMb());

        waterAccumMilli += stats.waterMilli();
        if (waterTank.getFluidAmount() <= 0) {
            waterAccumMilli = 0;
        } else {
            long wholeMb = waterAccumMilli / 1000;
            if (wholeMb > 0) {
                int drained = drain(waterTank, (int) Math.min(wholeMb, Integer.MAX_VALUE));
                waterAccumMilli -= (long) drained * 1000;
            }
        }

        long wholeSteamMb = solverState.milliSteam / 1000;
        if (wholeSteamMb > 0) {
            int want = (int) Math.min(wholeSteamMb, STEAM_CAPACITY_MB);
            int filled = steamTank.fill(
                    new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), want),
                    IFluidHandler.FluidAction.EXECUTE);
            solverState.milliSteam -= (long) filled * 1000;
            if (solverState.milliSteam > (long) STEAM_CAPACITY_MB * 1000) {
                solverState.milliSteam = (long) STEAM_CAPACITY_MB * 1000;
            }
        }

        openTowerTick(serverLevel, stats);
        forgeTick();
        active = stats.fuelMb() > 0 || stats.steamMilli() > 0 || forgeProgress > 0;
        syncLitState(serverLevel);
        setChanged();
    }

    private void syncLitState(ServerLevel serverLevel) {
        com.kuronami.molta.machine.MachineAtmosphere.syncLitState(serverLevel, worldPosition, getBlockState(), active);
        int tempK = getMaxTempK();
        boolean stateChanged = formed != lastSyncedFormed || active != lastSyncedActive
                || openTower != lastSyncedOpenTower;
        boolean tempChanged = Math.abs(tempK - lastSyncedTempK) >= 100 && (tickCount - lastSyncTick) >= 20;
        if (stateChanged || tempChanged) {
            lastSyncedFormed = formed;
            lastSyncedActive = active;
            lastSyncedOpenTower = openTower;
            lastSyncedTempK = tempK;
            lastSyncTick = tickCount;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private int drain(FluidTank tank, int amountMb) {
        if (amountMb <= 0) {
            return 0;
        }
        int drained = tank.drain(amountMb, IFluidHandler.FluidAction.EXECUTE).getAmount();
        return drained;
    }

    private void forgeTick() {
        CoreForgingRecipe recipe = null;
        int[] matchedSlots = null;
        ItemStack forgedResult = ItemStack.EMPTY;
        ResourceLocation recipeId = null;
        if (solverState != null && !solverState.scrammed() && level != null) {
            int effectiveTempK = MagmaCoreSolver.cellTempK(solverState.maxRodHeat()) + lastBonus * 100;
            CoreForgingRecipeInput input = new CoreForgingRecipeInput(
                    inventory.getStackInSlot(0), inventory.getStackInSlot(1), inventory.getStackInSlot(2));
            ItemStack out = inventory.getStackInSlot(3);
            for (RecipeHolder<CoreForgingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())) {
                CoreForgingRecipe candidate = holder.value();
                if (effectiveTempK < candidate.minTempK()) {
                    continue;
                }
                int[] slots = candidate.matchSlots(input);
                if (slots == null) {
                    continue;
                }
                ItemStack result = forgeResult(candidate, slots);
                boolean canOutput = !result.isEmpty() && (out.isEmpty()
                        || (ItemStack.isSameItemSameComponents(out, result)
                                && out.getCount() + result.getCount() <= out.getMaxStackSize()));
                if (!canOutput || steamTank.getFluidAmount() < candidate.steamPerTick()) {
                    continue;
                }
                recipe = candidate;
                matchedSlots = slots;
                forgedResult = result;
                recipeId = holder.id();
                break;
            }
        }
        if (recipe == null) {
            forgeProgress = 0;
            forgeDuration = FORGE_BASE_TICKS;
            lastForgeRecipeId = null;
            return;
        }
        if (!recipeId.equals(lastForgeRecipeId)) {
            // A different recipe must never inherit the previous one's progress.
            forgeProgress = 0;
            lastForgeRecipeId = recipeId;
        }
        int baseDuration = Math.max(1, recipe.durationTicks() * 100 / (100 + 35 * lastBonus));
        forgeDuration = MoltaConfig.scaleDurationPercent(baseDuration, MoltaConfig.coreForgingTimePercent());
        drain(steamTank, recipe.steamPerTick());
        forgeProgress++;
        if (forgeProgress >= forgeDuration) {
            forgeProgress = 0;
            for (int slot : matchedSlots) {
                inventory.extractItem(slot, 1, false);
            }
            ItemStack out = inventory.getStackInSlot(3);
            if (out.isEmpty()) {
                inventory.setStackInSlot(3, forgedResult.copy());
            } else {
                out.grow(forgedResult.getCount());
                inventory.setStackInSlot(3, out);
            }
        }
    }

    /**
     * Recipe output with the enchantments of enchanted gear inputs carried
     * over, so upgrading an enchanted dwarven piece never strips it.
     */
    private ItemStack forgeResult(CoreForgingRecipe recipe, int[] slots) {
        ItemStack result = recipe.result().copy();
        if (!isEquipmentOrTool(result)) {
            return result;
        }
        ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(
                result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        boolean changed = false;
        for (int slot : slots) {
            ItemStack input = inventory.getStackInSlot(slot);
            if (!isEquipmentOrTool(input)) {
                continue;
            }
            ItemEnchantments enchantments = input.get(DataComponents.ENCHANTMENTS);
            if (enchantments == null || enchantments.isEmpty()) {
                continue;
            }
            for (var entry : enchantments.entrySet()) {
                merged.upgrade(entry.getKey(), entry.getIntValue());
                changed = true;
            }
        }
        if (changed) {
            result.set(DataComponents.ENCHANTMENTS, merged.toImmutable());
        }
        return result;
    }

    /** Gear and tools whose enchantments follow an upgrade, as opposed to plain materials. */
    private static boolean isEquipmentOrTool(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof ArmorItem
                || stack.getItem() instanceof SmithingHammerItem
                || stack.getItem() instanceof SteamGrappleItem
                || stack.isDamageableItem());
    }

    // ------------------------------------------------------- open-tower core

    private void openTowerTick(ServerLevel serverLevel, MagmaCoreSolver.TickStats stats) {
        int tempK = getMaxTempK();
        if (tickCount % MagmaCoreSolver.OPEN_TOWER_HAZARD_INTERVAL == 0
                && tempK >= MagmaCoreSolver.OPEN_TOWER_HAZARD_MIN_TEMP_K) {
            damageInteriorEntities(serverLevel);
        }
        if (tickCount % 8 == 0 && tempK >= 1600) {
            emitForgePlume(serverLevel);
        }
        if (stats.scramTriggered()) {
            emitScramShockwave(serverLevel);
        }
    }

    @Nullable
    private AABB interiorBox() {
        if (origin == null || extX < 3 || extY < 3 || extZ < 3) {
            return null;
        }
        return new AABB(
                origin.getX() + 1, origin.getY() + 1, origin.getZ() + 1,
                origin.getX() + extX - 1, origin.getY() + extY - 1, origin.getZ() + extZ - 1);
    }

    private void damageInteriorEntities(ServerLevel serverLevel) {
        AABB box = interiorBox();
        if (box == null) {
            return;
        }
        for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, box)) {
            if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
                continue;
            }
            entity.hurt(serverLevel.damageSources().inFire(),
                    MagmaCoreSolver.OPEN_TOWER_HAZARD_DAMAGE);
        }
    }

    /**
     * Replaces any liquid that seeped into the core interior or into an
     * open side-wall window with air; the shell is never broken. Runs before
     * revalidation, so an outside water source cannot tear an open tower down.
     */
    private void evaporateInteriorLiquids(ServerLevel serverLevel) {
        if (origin == null || extX < 3 || extY < 3 || extZ < 3) {
            return;
        }
        boolean sizzled = false;
        for (int y = 1; y < extY - 1; y++) {
            for (int z = 1; z < extZ - 1; z++) {
                for (int x = 1; x < extX - 1; x++) {
                    sizzled |= evaporateLiquidAt(serverLevel, origin.offset(x, y, z));
                }
            }
        }
        // Side-wall central windows (the open-tower openings) are part of the
        // shell, so liquid flowing in there must vanish too.
        for (int y = 2; y <= extY - 3; y++) {
            for (int z = 2; z <= extZ - 3; z++) {
                sizzled |= evaporateLiquidAt(serverLevel, origin.offset(0, y, z));
                sizzled |= evaporateLiquidAt(serverLevel, origin.offset(extX - 1, y, z));
            }
            for (int x = 2; x <= extX - 3; x++) {
                sizzled |= evaporateLiquidAt(serverLevel, origin.offset(x, y, 0));
                sizzled |= evaporateLiquidAt(serverLevel, origin.offset(x, y, extZ - 1));
            }
        }
        if (sizzled) {
            serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.8F, 0.85F);
        }
    }

    /** Replaces one liquid cell with air; returns true when something sizzled. */
    private boolean evaporateLiquidAt(ServerLevel serverLevel, BlockPos cell) {
        if (!serverLevel.isLoaded(cell)) {
            return false;
        }
        BlockState state = serverLevel.getBlockState(cell);
        if (state.getFluidState().isEmpty()) {
            return false;
        }
        serverLevel.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(),
                cell.getX() + 0.5, cell.getY() + 0.6, cell.getZ() + 0.5,
                8, 0.25, 0.3, 0.25, 0.02);
        return true;
    }

    private void emitForgePlume(ServerLevel serverLevel) {
        if (origin == null) {
            return;
        }
        var random = serverLevel.random;
        double cx = origin.getX() + extX * 0.5;
        double cz = origin.getZ() + extZ * 0.5;
        double top = origin.getY() + extY;
        for (int i = 0; i < 2; i++) {
            double y = top + 6.0 + random.nextDouble() * 4.0;
            serverLevel.sendParticles(ModParticles.EMBER_MOTE.get(),
                    cx + (random.nextDouble() - 0.5) * 2.0, y,
                    cz + (random.nextDouble() - 0.5) * 2.0,
                    1, 0.1, 0.35, 0.1, 0.01);
        }
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), cx, top + 1.0, cz,
                2, 0.4, 0.4, 0.4, 0.01);
    }

    private void emitScramShockwave(ServerLevel serverLevel) {
        if (origin == null) {
            return;
        }
        double cx = origin.getX() + extX * 0.5;
        double cy = origin.getY() + extY * 0.5;
        double cz = origin.getZ() + extZ * 0.5;
        for (int ring = 0; ring < 3; ring++) {
            serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(),
                    cx, cy + ring * 0.4, cz,
                    20, 0.4 + ring * 0.4, 0.08, 0.4 + ring * 0.4, 0.25 + ring * 0.15);
        }
        serverLevel.playSound(null, worldPosition, ModSounds.OVERPRESSURE_VENT.get(),
                SoundSource.BLOCKS, 1.4F, 0.7F);
        serverLevel.playSound(null, worldPosition, SoundEvents.GENERIC_EXTINGUISH_FIRE,
                SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    // --------------------------------------------------------- shell scan

    private boolean rescan(ServerLevel serverLevel) {
        if (origin != null && extX > 0) {
            MagmaCoreSolver.Result cached = validateAt(serverLevel, origin, extX, extY, extZ);
            if (cached.valid()) {
                adopt(serverLevel, origin, extX, extY, extZ, cached.openTower());
                return true;
            }
            if (cached.error() == MagmaCoreSolver.ErrorKind.UNLOADED) {
                suspended = true;
                return false;
            }
        }
        boolean sawUnloaded = false;
        for (int ey = MagmaCoreSolver.MIN_EXT_Y; ey <= MagmaCoreSolver.MAX_EXT_Y; ey++) {
            for (int ex = MagmaCoreSolver.MIN_EXT_XZ; ex <= MagmaCoreSolver.MAX_EXT_XZ; ex++) {
                for (int ez = MagmaCoreSolver.MIN_EXT_XZ; ez <= MagmaCoreSolver.MAX_EXT_XZ; ez++) {
                    for (int oy = 0; oy < ey; oy++) {
                        for (int ox = 0; ox < ex; ox++) {
                            for (int oz = 0; oz < ez; oz++) {
                                BlockPos candidate = worldPosition.offset(-ox, -oy, -oz);
                                if (!serverLevel.isLoaded(candidate)) {
                                    sawUnloaded = true;
                                    continue;
                                }
                                MagmaCoreSolver.Result result =
                                        validateAt(serverLevel, candidate, ex, ey, ez);
                                if (result.valid()) {
                                    adopt(serverLevel, candidate, ex, ey, ez, result.openTower());
                                    return true;
                                }
                                if (result.error() == MagmaCoreSolver.ErrorKind.UNLOADED) {
                                    sawUnloaded = true;
                                }
                            }
                        }
                    }
                }
            }
        }
        formed = false;
        openTower = false;
        suspended = sawUnloaded;
        // Keep solverState (heat, fuel, overheat, scram cooldown) and the last
        // known origin/extents so a rebuilt shell resumes from the preserved
        // simulation instead of restarting cold; adopt() remaps it if the
        // interior layout changed.
        return false;
    }

    private MagmaCoreSolver.Result validateAt(ServerLevel serverLevel, BlockPos candidateOrigin,
            int ex, int ey, int ez) {
        MagmaCoreSolver.BlockView view = (x, y, z) -> {
            BlockPos cell = candidateOrigin.offset(x, y, z);
            if (!serverLevel.isLoaded(cell)) {
                return null;
            }
            return BuiltInRegistries.BLOCK.getKey(serverLevel.getBlockState(cell).getBlock()).toString();
        };
        MagmaCoreSolver.Result result = MagmaCoreSolver.validateShell(view, ex, ey, ez);
        if (!result.valid()) {
            return result;
        }
        int rx = worldPosition.getX() - candidateOrigin.getX();
        int ry = worldPosition.getY() - candidateOrigin.getY();
        int rz = worldPosition.getZ() - candidateOrigin.getZ();
        if (!MagmaCoreSolver.ID_CONTROLLER.equals(view.blockId(rx, ry, rz))) {
            return MagmaCoreSolver.Result.fail(MagmaCoreSolver.ErrorKind.CONTROLLER_COUNT, rx, ry, rz);
        }
        return result;
    }

    private void adopt(ServerLevel serverLevel, BlockPos newOrigin, int ex, int ey, int ez,
            boolean openTowerShell) {
        MagmaCoreSolver.BlockView view = (x, y, z) -> {
            BlockPos cell = newOrigin.offset(x, y, z);
            if (!serverLevel.isLoaded(cell)) {
                return null;
            }
            return BuiltInRegistries.BLOCK.getKey(serverLevel.getBlockState(cell).getBlock()).toString();
        };
        short[] cells = MagmaCoreSolver.snapshotCells(view, ex, ey, ez);
        int ix = ex - 2;
        int iy = ey - 2;
        int iz = ez - 2;
        if (solverState == null) {
            solverState = new MagmaCoreSolver.State(ix, iy, iz, cells);
        } else if (solverState.dx != ix || solverState.dy != iy || solverState.dz != iz
                || !java.util.Arrays.equals(solverState.cells, cells)) {
            solverState = MagmaCoreSolver.remapState(solverState, ix, iy, iz, cells);
        }
        origin = newOrigin;
        extX = ex;
        extY = ey;
        extZ = ez;
        formed = true;
        openTower = openTowerShell;
        suspended = false;
    }

    // ----------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("BlazeTank", blazeTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CoolantTank", coolantTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CatalystTank", catalystTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("ForgeProgress", forgeProgress);
        if (lastForgeRecipeId != null) {
            tag.putString("ForgeRecipe", lastForgeRecipeId.toString());
        }
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Active", active);
        tag.putBoolean("OpenTower", openTower);
        tag.putInt("RenderTempK", getMaxTempK());
        if (origin != null) {
            tag.putInt("OriginX", origin.getX());
            tag.putInt("OriginY", origin.getY());
            tag.putInt("OriginZ", origin.getZ());
            tag.putInt("ExtX", extX);
            tag.putInt("ExtY", extY);
            tag.putInt("ExtZ", extZ);
        }
        if (solverState != null) {
            int[] cells = new int[solverState.cells.length];
            for (int i = 0; i < cells.length; i++) {
                cells[i] = solverState.cells[i];
            }
            tag.putIntArray("Cells", cells);
            tag.putIntArray("Heat", solverState.heat);
            tag.putIntArray("FuelAccum", solverState.fuelAccum);
            tag.putInt("DimX", solverState.dx);
            tag.putInt("DimY", solverState.dy);
            tag.putInt("DimZ", solverState.dz);
            tag.putLong("MilliSteam", solverState.milliSteam);
            tag.putInt("OverheatTicks", solverState.overheatTicks);
            tag.putInt("ScramCooldownTicks", solverState.scramCooldownTicks);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("BlazeTank")) {
            blazeTank.readFromNBT(provider, tag.getCompound("BlazeTank"));
        }
        if (tag.contains("CoolantTank")) {
            coolantTank.readFromNBT(provider, tag.getCompound("CoolantTank"));
        }
        if (tag.contains("CatalystTank")) {
            catalystTank.readFromNBT(provider, tag.getCompound("CatalystTank"));
        }
        forgeProgress = tag.getInt("ForgeProgress");
        lastForgeRecipeId = tag.contains("ForgeRecipe")
                ? ResourceLocation.tryParse(tag.getString("ForgeRecipe")) : null;
        formed = tag.getBoolean("Formed");
        active = tag.getBoolean("Active");
        openTower = tag.getBoolean("OpenTower");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
        if (tag.contains("OriginX")) {
            origin = new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ"));
            extX = tag.getInt("ExtX");
            extY = tag.getInt("ExtY");
            extZ = tag.getInt("ExtZ");
        }
        if (tag.contains("Cells")) {
            int[] cellInts = tag.getIntArray("Cells");
            int dx = tag.getInt("DimX");
            int dy = tag.getInt("DimY");
            int dz = tag.getInt("DimZ");
            if (dx > 0 && dy > 0 && dz > 0 && cellInts.length == dx * dy * dz) {
                short[] cells = new short[cellInts.length];
                for (int i = 0; i < cellInts.length; i++) {
                    cells[i] = (short) cellInts[i];
                }
                solverState = new MagmaCoreSolver.State(dx, dy, dz, cells);
                int[] heat = tag.getIntArray("Heat");
                if (heat.length == cells.length) {
                    System.arraycopy(heat, 0, solverState.heat, 0, cells.length);
                }
                int[] fuel = tag.getIntArray("FuelAccum");
                if (fuel.length == cells.length) {
                    System.arraycopy(fuel, 0, solverState.fuelAccum, 0, cells.length);
                }
                solverState.milliSteam = tag.getLong("MilliSteam");
                solverState.overheatTicks = tag.getInt("OverheatTicks");
                solverState.scramCooldownTicks = tag.getInt("ScramCooldownTicks");
            }
        }
        // solverState/origin are kept even when unformed so heat and the
        // scram cooldown survive a save/load while the shell is broken.
        lastSyncedFormed = formed;
        lastSyncedActive = active;
        lastSyncedOpenTower = openTower;
        lastSyncedTempK = getMaxTempK();
        lastSyncTick = tickCount;
    }

    /** Lightweight render-only update tag (~100 bytes) instead of full solver arrays (~4 KB). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Active", active);
        tag.putBoolean("OpenTower", openTower);
        tag.putInt("RenderTempK", getMaxTempK());
        if (origin != null) {
            tag.putInt("OriginX", origin.getX());
            tag.putInt("OriginY", origin.getY());
            tag.putInt("OriginZ", origin.getZ());
            tag.putInt("ExtX", extX);
            tag.putInt("ExtY", extY);
            tag.putInt("ExtZ", extZ);
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        formed = tag.getBoolean("Formed");
        active = tag.getBoolean("Active");
        openTower = tag.getBoolean("OpenTower");
        clientRenderTempK = tag.contains("RenderTempK") ? tag.getInt("RenderTempK") : 300;
        if (tag.contains("OriginX")) {
            origin = new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ"));
            extX = tag.getInt("ExtX");
            extY = tag.getInt("ExtY");
            extZ = tag.getInt("ExtZ");
        } else {
            origin = null;
        }
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
            HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag, lookupProvider);
        }
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Controller capability view shared by the controller and its ports:
     * water / blaze / coolant / catalyst are fill-only, steam is drain-only.
     */
    private final class CoreHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 5;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tankFluid(tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankFluid(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tankFluid(tank).isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            FluidTank target = fillTarget(resource.getFluid());
            return target != null ? target.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get()) {
                return FluidStack.EMPTY;
            }
            return steamTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steamTank.drain(maxDrain, action);
        }

        private FluidTank tankFluid(int tank) {
            return switch (tank) {
                case 0 -> waterTank;
                case 1 -> steamTank;
                case 2 -> blazeTank;
                case 3 -> coolantTank;
                default -> catalystTank;
            };
        }

        private FluidTank fillTarget(net.minecraft.world.level.material.Fluid fluid) {
            if (fluid == Fluids.WATER || fluid == ModFluids.CONDENSATE_WATER.get()) {
                return waterTank;
            }
            if (fluid == ModFluids.BLAZE_FUEL.get()) {
                return blazeTank;
            }
            if (fluid == ModFluids.COOLANT_FLUID.get()) {
                return coolantTank;
            }
            if (fluid == ModFluids.CATALYST_OIL.get()) {
                return catalystTank;
            }
            return null;
        }
    }
}
