package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import com.kuronami.molta.registry.block.MagmaCoreControllerBlock;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.network.CameraShakeServer;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemInventory;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Magma Core monument controller. One placed controller owns the whole
 * 3x3x3 crust-melting furnace: three supply systems (water, geothermal fuel,
 * coolant), a 1,600 K thermal model ({@link MagmaCoreThermalLogic}),
 * moltanium core forging and a large superheated-steam output that is
 * pushed into adjacent pipes. Overheating dumps the core (SCRAM) without
 * destroying a single block.
 */
public class MagmaCoreBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int FUEL_CAPACITY_MB = 16_000;
    public static final int COOLANT_CAPACITY_MB = 16_000;
    public static final int WATER_CAPACITY_MB = 16_000;
    public static final int OUTPUT_CAPACITY_MB = 64_000;

    public static final int FORGE_BASE_TICKS = 200;

    public static final int STATE_INVALID = 0;
    public static final int STATE_VALID = 1;
    public static final int STATE_SUSPENDED = 2;
    public static final int STATE_SCRAM = 3;

    private final MoltaItemInventory inventory = new MoltaItemInventory(4) {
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
            for (CoreForgingRecipe holder : recipes) {
                for (Ingredient ingredient : holder.getIngredients()) {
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

    private final MoltaFluidTank fuelTank = tank(FUEL_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.GEOTHERMAL_FUEL.get());
    private final MoltaFluidTank coolantTank = tank(COOLANT_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.COOLANT_FLUID.get());
    private final MoltaFluidTank waterTank = tank(WATER_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final MoltaFluidTank outputSteamTank = tank(OUTPUT_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final MoltaFluidHandler externalHandler = new CoreHandler();
    private final Map<String, BlockFluidCache> caches =
            new java.util.HashMap<>();

    /** The deployed deploy clip is 1.6 s (32 ticks) long. */
    private static final int DEPLOY_TICKS = 32;

    private final MachineAnimation<MagmaCoreBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive,
                    this::visualStage, DEPLOY_TICKS);

    private int temperatureK = MagmaCoreThermalLogic.AMBIENT_K;
    private int scramCooldownTicks;
    private boolean active;
    private boolean overclock;
    private boolean lastActiveSync;
    private MagmaCoreThermalLogic.CoolantThrottle throttle = MagmaCoreThermalLogic.CoolantThrottle.SAFE;
    private boolean forgingActive;
    private int dangerWarningCooldown;
    private int forgeProgress;
    private int forgeDuration = FORGE_BASE_TICKS;
    /** Superheated steam made by the water consumed this tick (0 while not forging). */
    private int steamMadeThisTick;
    @Nullable
    private ResourceLocation lastForgeRecipeId;

    public MagmaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), pos, state);
    }

    private MoltaFluidTank tank(int capacity, java.util.function.Predicate<MoltaFluidStack> validator) {
        return new MoltaFluidTank(capacity, validator) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    // ------------------------------------------------------------------ API

    public MoltaItemInventory getInventory() {
        return inventory;
    }

    public MoltaFluidTank getFuelTank() {
        return fuelTank;
    }

    public MoltaFluidTank getCoolantTank() {
        return coolantTank;
    }

    public MoltaFluidTank getWaterTank() {
        return waterTank;
    }

    /** Superheated-steam output tank: drained by pipes and the forge, never filled by pipes. */
    public MoltaFluidTank getOutputTank() {
        return outputSteamTank;
    }

    public int getFuelAmount() {
        return fuelTank.getFluidAmount();
    }

    /** Kept under the old name so existing display code keeps working. */
    public int getBlazeAmount() {
        return fuelTank.getFluidAmount();
    }

    public int getCoolantAmount() {
        return coolantTank.getFluidAmount();
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public int getOutputAmount() {
        return outputSteamTank.getFluidAmount();
    }

    public int getTemperatureK() {
        return temperatureK;
    }

    public int getMaxTempK() {
        return temperatureK;
    }

    public int getScramCooldownTicks() {
        return scramCooldownTicks;
    }

    public boolean isScrammed() {
        return scramCooldownTicks > 0;
    }

    public boolean isOverclock() {
        return overclock;
    }

    public MagmaCoreThermalLogic.CoolantThrottle getThrottle() {
        return throttle;
    }

    public void setThrottle(MagmaCoreThermalLogic.CoolantThrottle next) {
        this.throttle = next == null ? MagmaCoreThermalLogic.CoolantThrottle.SAFE : next;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Cycles the coolant throttle (SAFE -> OVERCLOCK -> RAZOR -> OFF -> SAFE) with a valve sound. */
    public MagmaCoreThermalLogic.CoolantThrottle cycleThrottle() {
        throttle = throttle.next();
        setChanged();
        if (level != null && !level.isClientSide()) {
            MoltaSoundCues.playValveTurn(level, worldPosition, SoundSource.BLOCKS,
                    0.70F, 0.90F + throttle.ordinal() * 0.12F);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return throttle;
    }

    /** The monument always forms from one placement, so a controller is always whole. */
    public boolean isFormed() {
        return true;
    }

    public int stateCode() {
        return scramCooldownTicks > 0 ? STATE_SCRAM : STATE_VALID;
    }

    public int getLastSteamPerTickMb() {
        if (!active) {
            return 0;
        }
        return steamMadeThisTick > 0
                ? steamMadeThisTick
                : (int) Math.round(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK
                        * MagmaCoreThermalLogic.steamOutputMultiplier(temperatureK));
    }

    public int getForgeProgress() {
        return forgeProgress;
    }

    public int getForgeDuration() {
        return forgeDuration;
    }

    public int comparatorOutput() {
        return MagmaCoreThermalLogic.comparatorOutput(temperatureK);
    }

    @Override
    public boolean isActive() {
        return active;
    }

    private int visualStage() {
        return overclock ? 1 : 0;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, (float) outputSteamTank.getFluidAmount() / OUTPUT_CAPACITY_MB));
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return externalHandler;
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
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    // ------------------------------------------------------------- ticking

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        stepThermal(serverLevel);
        boolean forging = active;
        if (forging) {
            produceOutput();
            forgeTick();
        } else {
            forgingActive = false;
            forgeProgress = 0;
            forgeDuration = FORGE_BASE_TICKS;
            lastForgeRecipeId = null;
        }
        pushOutput(serverLevel);
        boolean activeChanged = forging != lastActiveSync;
        if (activeChanged) {
            lastActiveSync = forging;
            com.kuronami.molta.machine.MachineAtmosphere.syncLitState(
                    serverLevel, worldPosition, getBlockState(), forging);
        }
        if (serverLevel.getGameTime() % 10L == 0L || activeChanged) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        setChanged();
    }

    private void stepThermal(ServerLevel serverLevel) {
        if (dangerWarningCooldown > 0) {
            dangerWarningCooldown--;
        }
        boolean fuel = fuelTank.getFluidAmount() >= MagmaCoreThermalLogic.THERMAL_FUEL_MB_PER_TICK;
        boolean water = waterTank.getFluidAmount() > 0;
        int coolantDrain = MagmaCoreThermalLogic.coolantDrainMb(throttle);
        MagmaCoreThermalLogic.Coolant coolant =
                coolantDrain > 0 && coolantTank.getFluidAmount() >= coolantDrain
                        ? MagmaCoreThermalLogic.Coolant.COOLANT
                        : MagmaCoreThermalLogic.Coolant.NONE;

        boolean heating = fuel && water && scramCooldownTicks <= 0;
        int waterUsed = 0;
        if (heating) {
            fuelTank.drain(MagmaCoreThermalLogic.THERMAL_FUEL_MB_PER_TICK, MoltaFluidHandler.FluidAction.EXECUTE);
            waterUsed = Math.min(MagmaCoreThermalLogic.WATER_MB_PER_TICK, waterTank.getFluidAmount());
            waterTank.drain(waterUsed, MoltaFluidHandler.FluidAction.EXECUTE);
        }
        boolean cooling = scramCooldownTicks <= 0
                && coolantDrain > 0
                && MagmaCoreThermalLogic.coolingPerTick(temperatureK, coolant, throttle) > 0;
        if (cooling) {
            coolantTank.drain(coolantDrain, MoltaFluidHandler.FluidAction.EXECUTE);
        }

        MagmaCoreThermalLogic.StepResult step = MagmaCoreThermalLogic.step(
                temperatureK, scramCooldownTicks, water, fuel, coolant, forgingActive, throttle);
        temperatureK = step.temperatureK();
        scramCooldownTicks = step.scramCooldownTicks();
        overclock = step.overclock();
        active = step.forging();
        int baseSteam = MagmaCoreThermalLogic.steamFromWaterMb(waterUsed);
        steamMadeThisTick = active
                ? (int) Math.round(baseSteam * MagmaCoreThermalLogic.steamOutputMultiplier(temperatureK))
                : 0;
        if (step.scramTriggered()) {
            onScram(serverLevel);
        } else if (scramCooldownTicks > 0 && scramCooldownTicks % 10 == 0) {
            ventPlume(serverLevel, 6, 0.06D);
        } else if (scramCooldownTicks <= 0
                && temperatureK >= MagmaCoreThermalLogic.RAZOR_HEAT_THRESHOLD_K
                && serverLevel.getGameTime() % 10L == 0L) {
            emitDangerEffects(serverLevel);
        }
    }

    /** Emergency dump: loud vent and a steam burst, never a block break. */
    private void onScram(ServerLevel serverLevel) {
        double x = worldPosition.getX() + 0.5D;
        double y = worldPosition.getY() + 1.5D;
        double z = worldPosition.getZ() + 0.5D;
        MoltaSoundCues.playShockwaveBlast(serverLevel, worldPosition, SoundSource.BLOCKS, 0.65F, 0.75F);
        MoltaSoundCues.playSteamPuff(serverLevel, worldPosition, SoundSource.BLOCKS, 0.55F, 0.65F);
        CameraShakeServer.pulse(serverLevel, Vec3.atCenterOf(worldPosition), 16.0D, 0.55F, 10);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z,
                60, 1.4D, 1.0D, 1.4D, 0.16D);
        serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), x, y, z,
                24, 1.2D, 0.2D, 1.2D, 0.06D);
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), x, y, z,
                30, 1.0D, 1.2D, 1.0D, 0.04D);
        setChanged();
    }

    /** Sparks, steam jet and cooldown-gated warning whistle at or above 1,880 K. */
    private void emitDangerEffects(ServerLevel serverLevel) {
        double x = worldPosition.getX() + 0.5D;
        double y = worldPosition.getY() + 1.5D;
        double z = worldPosition.getZ() + 0.5D;
        serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), x, y, z,
                10, 0.9D, 0.8D, 0.9D, 0.08D);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y + 0.9D, z,
                8, 0.5D, 0.4D, 0.5D, 0.10D);
        if (dangerWarningCooldown <= 0) {
            MoltaSoundCues.playWhistleBlast(serverLevel, worldPosition, SoundSource.BLOCKS, 0.55F, 1.35F);
            dangerWarningCooldown = 40;
        }
    }

    private void ventPlume(ServerLevel serverLevel, int count, double speed) {
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                worldPosition.getX() + 0.5D, worldPosition.getY() + 2.4D, worldPosition.getZ() + 0.5D,
                count, 0.4D, 0.4D, 0.4D, speed);
    }

    private void produceOutput() {
        int amount = Math.min(steamMadeThisTick, outputSteamTank.getSpace());
        if (amount <= 0) {
            return;
        }
        outputSteamTank.fill(new MoltaFluidStack(ModFluids.SUPERHEATED_STEAM.get(), amount),
                MoltaFluidHandler.FluidAction.EXECUTE);
    }

    // ------------------------------------------------------------- forging

    private void forgeTick() {
        CoreForgingRecipe recipe = null;
        int[] matchedSlots = null;
        ItemStack forgedResult = ItemStack.EMPTY;
        ResourceLocation recipeId = null;
        if (level != null) {
            int effectiveTempK = MagmaCoreThermalLogic.forgeTemperatureK(temperatureK);
            CoreForgingRecipeInput input = new CoreForgingRecipeInput(
                    inventory.getStackInSlot(0), inventory.getStackInSlot(1), inventory.getStackInSlot(2));
            ItemStack out = inventory.getStackInSlot(3);
            for (CoreForgingRecipe holder
                    : level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())) {
                CoreForgingRecipe candidate = holder;
                if (effectiveTempK < candidate.minTempK()) {
                    continue;
                }
                int[] slots = candidate.matchSlots(input);
                if (slots == null) {
                    continue;
                }
                ItemStack result = forgeResult(candidate, slots);
                boolean canOutput = !result.isEmpty() && (out.isEmpty()
                        || (ItemStack.isSameItemSameTags(out, result)
                                && out.getCount() + result.getCount() <= out.getMaxStackSize()));
                if (!canOutput || outputSteamTank.getFluidAmount() < candidate.steamPerTick()) {
                    continue;
                }
                recipe = candidate;
                matchedSlots = slots;
                forgedResult = result;
                recipeId = holder.getId();
                break;
            }
        }
        if (recipe == null) {
            forgingActive = false;
            forgeProgress = 0;
            forgeDuration = FORGE_BASE_TICKS;
            lastForgeRecipeId = null;
            return;
        }
        forgingActive = true;
        if (!recipeId.equals(lastForgeRecipeId)) {
            // A different recipe must never inherit the previous one's progress.
            forgeProgress = 0;
            lastForgeRecipeId = recipeId;
        }
        int baseDuration = Math.max(1, recipe.durationTicks());
        forgeDuration = MoltaConfig.scaleDurationPercent(baseDuration, MoltaConfig.coreForgingTimePercent());
        outputSteamTank.drain(recipe.steamPerTick(), MoltaFluidHandler.FluidAction.EXECUTE);
        int progressStep = Math.max(1, (int) Math.round(MagmaCoreThermalLogic.forgeSpeedMultiplier(temperatureK)));
        forgeProgress += progressStep;
        if (forgeProgress >= forgeDuration) {
            forgeProgress = 0;
            for (int slot : matchedSlots) {
                inventory.extractItem(slot, 1, false);
            }
            int producedCount = forgedResult.getCount();
            float bonusChance = MagmaCoreThermalLogic.overclockBonusChance(temperatureK);
            if (bonusChance > 0.0F
                    && forgedResult.getMaxStackSize() > 1
                    && level != null
                    && level.getRandom().nextFloat() < bonusChance) {
                producedCount += 1;
            }
            ItemStack out = inventory.getStackInSlot(3);
            int overflow = 0;
            if (out.isEmpty()) {
                ItemStack created = forgedResult.copy();
                int placed = Math.min(producedCount, created.getMaxStackSize());
                created.setCount(placed);
                inventory.setStackInSlot(3, created);
                overflow = producedCount - placed;
            } else {
                int canAdd = Math.max(0, out.getMaxStackSize() - out.getCount());
                int added = Math.min(producedCount, canAdd);
                out.grow(added);
                inventory.setStackInSlot(3, out);
                overflow = producedCount - added;
            }
            if (overflow > 0 && level != null && !level.isClientSide()) {
                ItemStack dropStack = forgedResult.copy();
                dropStack.setCount(overflow);
                ItemEntity entity = new ItemEntity(level,
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 1.1D, worldPosition.getZ() + 0.5D,
                        dropStack);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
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
        Map<Enchantment, Integer> merged = new HashMap<>(EnchantmentHelper.getEnchantments(result));
        boolean changed = false;
        for (int slot : slots) {
            ItemStack input = inventory.getStackInSlot(slot);
            if (!isEquipmentOrTool(input)) {
                continue;
            }
            Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(input);
            if (enchantments.isEmpty()) {
                continue;
            }
            for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
                if (entry.getValue() > merged.getOrDefault(entry.getKey(), 0)) {
                    merged.put(entry.getKey(), entry.getValue());
                }
                changed = true;
            }
        }
        if (changed) {
            EnchantmentHelper.setEnchantments(merged, result);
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

    // --------------------------------------------------------------- output

    private void pushOutput(ServerLevel serverLevel) {
        var cells = com.kuronami.molta.machine.MachinePlacementSupport.occupiedPositions(
                worldPosition, getBlockState().getValue(
                        com.kuronami.molta.registry.block.MagmaCoreControllerBlock.FACING),
                com.kuronami.molta.registry.block.MagmaCoreControllerBlock.FOOTPRINT);
        SteamSegment segment = SteamNetworkManager.get(serverLevel).adjacentSegment(serverLevel, cells);
        int rated = SteamPressureNetworkLogic.magmaCoreSupplyPressureMbar(overclock);
        int maxPush = (int) Math.round(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK
                * MagmaCoreThermalLogic.steamOutputMultiplier(temperatureK));
        int remaining = Math.min(maxPush, outputSteamTank.getFluidAmount());
        if (remaining <= 0) {
            if (active && segment != null) {
                segment.reportSupplyPressure(rated);
            }
            return;
        }
        long segmentBefore = segment != null ? segment.amountMb() : 0;
        MoltaFluidStack stored = outputSteamTank.getFluidInTank(0);
        var cellSet = new java.util.HashSet<>(cells);
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                if (remaining <= 0) {
                    if (segment != null) {
                        segment.reportSupplyPressure(rated);
                    }
                    recordCoreSupply(segment, segmentBefore);
                    return;
                }
                BlockPos neighborPos = cell.relative(dir);
                if (cellSet.contains(neighborPos)) {
                    continue;
                }
                MoltaFluidHandler dest = handlerAt(neighborPos, dir.getOpposite(), serverLevel);
                if (dest == null || dest == externalHandler) {
                    continue;
                }
                MoltaFluidStack offer = stored.copy();
                offer.setAmount(remaining);
                int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
                if (accepted <= 0) {
                    continue;
                }
                offer.setAmount(accepted);
                int moved = dest.fill(offer, MoltaFluidHandler.FluidAction.EXECUTE);
                if (moved > 0) {
                    outputSteamTank.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE);
                    remaining -= moved;
                }
            }
        }
        if (segment != null) {
            segment.reportSupplyPressure(rated);
        }
        recordCoreSupply(segment, segmentBefore);
    }

    private void recordCoreSupply(@Nullable SteamSegment segment, long beforeAmount) {
        if (segment == null) {
            return;
        }
        long added = segment.amountMb() - beforeAmount;
        if (added > 0) {
            segment.recordSupplyFlow((int) Math.min(added, Integer.MAX_VALUE));
        }
    }

    private MoltaFluidHandler handlerAt(BlockPos pos, Direction side, ServerLevel serverLevel) {
        String key = pos + "|" + side.getSerializedName();
        BlockFluidCache cache = caches.computeIfAbsent(key,
                k -> MoltaTransfer.get().createFluidCache( serverLevel, pos, side));
        return cache.getCapability();
    }

    // ---------------------------------------------------- GeckoLib animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<MagmaCoreBlockEntity> animation() {
        return animation;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    // ----------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.put("FuelTank", fuelTank.writeToNBT(new CompoundTag()));
        tag.put("CoolantTank", coolantTank.writeToNBT(new CompoundTag()));
        tag.put("WaterTank", waterTank.writeToNBT(new CompoundTag()));
        tag.put("OutputTank", outputSteamTank.writeToNBT(new CompoundTag()));
        tag.putInt("TemperatureK", temperatureK);
        tag.putInt("ScramCooldown", scramCooldownTicks);
        tag.putInt("ForgeProgress", forgeProgress);
        if (lastForgeRecipeId != null) {
            tag.putString("ForgeRecipe", lastForgeRecipeId.toString());
        }
        tag.putBoolean("Active", active);
        tag.putBoolean("Overclock", overclock);
        tag.putString("Throttle", throttle.key());
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        if (tag.contains("FuelTank")) {
            fuelTank.readFromNBT(tag.getCompound("FuelTank"));
        } else if (tag.contains("BlazeTank")) {
            fuelTank.readFromNBT(tag.getCompound("BlazeTank"));
        }
        if (tag.contains("CoolantTank")) {
            coolantTank.readFromNBT(tag.getCompound("CoolantTank"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(tag.getCompound("WaterTank"));
        }
        if (tag.contains("OutputTank")) {
            outputSteamTank.readFromNBT(tag.getCompound("OutputTank"));
        }
        temperatureK = tag.contains("TemperatureK")
                ? tag.getInt("TemperatureK")
                : (tag.contains("TempK")
                        ? tag.getInt("TempK")
                        : Math.max(MagmaCoreThermalLogic.AMBIENT_K, tag.getInt("RenderTempK")));
        scramCooldownTicks = tag.contains("ScramCooldown")
                ? tag.getInt("ScramCooldown")
                : tag.getInt("Scram");
        forgeProgress = tag.getInt("ForgeProgress");
        forgingActive = forgeProgress > 0;
        lastForgeRecipeId = tag.contains("ForgeRecipe")
                ? ResourceLocation.tryParse(tag.getString("ForgeRecipe")) : null;
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        overclock = tag.getBoolean("Overclock");
        throttle = tag.contains("Throttle")
                ? MagmaCoreThermalLogic.CoolantThrottle.byKey(tag.getString("Throttle"))
                : MagmaCoreThermalLogic.CoolantThrottle.SAFE;
        animation.loadDeployTag(tag);
    }

    /** Lightweight render/HUD update tag instead of the full tank inventory. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", active);
        tag.putBoolean("Overclock", overclock);
        tag.putString("Throttle", throttle.key());
        tag.putInt("TempK", temperatureK);
        tag.putInt("Scram", scramCooldownTicks);
        tag.putInt("Fuel", fuelTank.getFluidAmount());
        tag.putInt("Coolant", coolantTank.getFluidAmount());
        tag.putInt("Water", waterTank.getFluidAmount());
        tag.putInt("Output", outputSteamTank.getFluidAmount());
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
        animation.filterUpdateTag(tag);
        return tag;
    }

    // NeoForge IBlockEntityExtension hook (no @Override for pure-vanilla common compile).
    public void handleUpdateTag(CompoundTag tag) {
        active = tag.getBoolean("Active");
        overclock = tag.getBoolean("Overclock");
        throttle = tag.contains("Throttle")
                ? MagmaCoreThermalLogic.CoolantThrottle.byKey(tag.getString("Throttle"))
                : MagmaCoreThermalLogic.CoolantThrottle.SAFE;
        temperatureK = tag.contains("TempK") ? tag.getInt("TempK") : MagmaCoreThermalLogic.AMBIENT_K;
        scramCooldownTicks = tag.getInt("Scram");
        animation.loadDeployTag(tag);
    }

    // NeoForge IBlockEntityExtension hook (no @Override for pure-vanilla common compile).
    public void onDataPacket(net.minecraft.network.Connection net,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag);
        }
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------- fluid handling

    /**
     * Controller capability view: water / geothermal fuel / coolant fill the
     * matching supply tank and the superheated-steam output is drain-only.
     */
    private final class CoreHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 4;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tankFluid(tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankFluid(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            if (tank == 3) {
                return false;
            }
            return tankFluid(tank).isFluidValid(0, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidTank target = fillTarget(resource.getFluid());
            return target != null ? target.fill(resource, action) : 0;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.SUPERHEATED_STEAM.get()) {
                return MoltaFluidStack.EMPTY;
            }
            return outputSteamTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return outputSteamTank.drain(maxDrain, action);
        }

        private MoltaFluidTank tankFluid(int tank) {
            return switch (tank) {
                case 0 -> waterTank;
                case 1 -> fuelTank;
                case 2 -> coolantTank;
                default -> outputSteamTank;
            };
        }

        private MoltaFluidTank fillTarget(Fluid fluid) {
            if (fluid == ModFluids.GEOTHERMAL_FUEL.get()) {
                return fuelTank;
            }
            if (fluid == ModFluids.COOLANT_FLUID.get()) {
                return coolantTank;
            }
            if (fluid == Fluids.WATER) {
                return waterTank;
            }
            return null;
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(
                    waterTank, fuelTank, coolantTank, outputSteamTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot,
                    waterTank, fuelTank, coolantTank, outputSteamTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(
                    waterTank, fuelTank, coolantTank, outputSteamTank);
        }
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : MagmaCoreControllerBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
