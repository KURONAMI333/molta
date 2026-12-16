package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.item.SmithingHammerItem;
import com.kuronami.molta.item.SteamGrappleItem;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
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
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * Magma Core monument controller. One placed controller owns the whole
 * 3x3x3 crust-melting furnace: three supply systems (steam, geothermal
 * fuel, coolant), a 1,600 K thermal model ({@link MagmaCoreThermalLogic}),
 * moltanium core forging and a large superheated-steam output that is
 * pushed into adjacent pipes. Overheating dumps the core (SCRAM) without
 * destroying a single block.
 */
public class MagmaCoreBlockEntity extends BlockEntity implements IMoltaMachine, GeoBlockEntity {
    public static final int STEAM_CAPACITY_MB = 64_000;
    public static final int FUEL_CAPACITY_MB = 16_000;
    public static final int COOLANT_CAPACITY_MB = 16_000;
    public static final int WATER_CAPACITY_MB = 16_000;
    public static final int OUTPUT_CAPACITY_MB = 64_000;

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

    private final FluidTank steamTank = tank(STEAM_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.STEAM.get()
                    || stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final FluidTank fuelTank = tank(FUEL_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.GEOTHERMAL_FUEL.get());
    private final FluidTank coolantTank = tank(COOLANT_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.COOLANT_FLUID.get());
    private final FluidTank waterTank = tank(WATER_CAPACITY_MB,
            stack -> stack.getFluid() == Fluids.WATER);
    private final FluidTank outputTank = tank(OUTPUT_CAPACITY_MB,
            stack -> stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get());
    private final IFluidHandler externalHandler = new CoreHandler();
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);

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
    private int forgeProgress;
    private int forgeDuration = FORGE_BASE_TICKS;
    @Nullable
    private ResourceLocation lastForgeRecipeId;

    public MagmaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGMA_CORE_CONTROLLER.get(), pos, state);
    }

    private FluidTank tank(int capacity, java.util.function.Predicate<FluidStack> validator) {
        return new FluidTank(capacity, validator) {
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

    public FluidTank getSteamTank() {
        return steamTank;
    }

    public FluidTank getFuelTank() {
        return fuelTank;
    }

    public FluidTank getCoolantTank() {
        return coolantTank;
    }

    public FluidTank getWaterTank() {
        return waterTank;
    }

    public FluidTank getOutputTank() {
        return outputTank;
    }

    public int getSteamAmount() {
        return steamTank.getFluidAmount();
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
        return outputTank.getFluidAmount();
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

    /** The monument always forms from one placement, so a controller is always whole. */
    public boolean isFormed() {
        return true;
    }

    public int stateCode() {
        return scramCooldownTicks > 0 ? STATE_SCRAM : STATE_VALID;
    }

    public int getLastSteamPerTickMb() {
        return active ? MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK : 0;
    }

    public int getForgeProgress() {
        return forgeProgress;
    }

    public int getForgeDuration() {
        return forgeDuration;
    }

    public int comparatorOutput() {
        int capacity = outputTank.getCapacity();
        if (capacity <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(15,
                (int) Math.round(15.0 * outputTank.getFluidAmount() / capacity)));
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
        return Math.max(0.0F, Math.min(1.0F, (float) outputTank.getFluidAmount() / OUTPUT_CAPACITY_MB));
    }

    @Override
    public IFluidHandler externalFluidHandler() {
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
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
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
        boolean fuel = fuelTank.getFluidAmount() >= MagmaCoreThermalLogic.THERMAL_FUEL_MB_PER_TICK;
        boolean steam = steamTank.getFluidAmount() >= MagmaCoreThermalLogic.THERMAL_STEAM_MB_PER_TICK;
        MagmaCoreThermalLogic.Coolant coolant = MagmaCoreThermalLogic.Coolant.NONE;
        if (coolantTank.getFluidAmount() >= MagmaCoreThermalLogic.COOLANT_MB_PER_TICK) {
            coolant = MagmaCoreThermalLogic.Coolant.COOLANT;
        } else if (waterTank.getFluidAmount() >= MagmaCoreThermalLogic.WATER_MB_PER_TICK) {
            coolant = MagmaCoreThermalLogic.Coolant.WATER;
        }

        boolean heating = fuel && steam && scramCooldownTicks <= 0;
        if (heating) {
            fuelTank.drain(MagmaCoreThermalLogic.THERMAL_FUEL_MB_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
            steamTank.drain(MagmaCoreThermalLogic.THERMAL_STEAM_MB_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
        }
        boolean cooling = temperatureK > MagmaCoreThermalLogic.NOMINAL_K
                && coolant != MagmaCoreThermalLogic.Coolant.NONE;
        if (cooling) {
            if (coolant == MagmaCoreThermalLogic.Coolant.COOLANT) {
                coolantTank.drain(MagmaCoreThermalLogic.COOLANT_MB_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
            } else {
                waterTank.drain(MagmaCoreThermalLogic.WATER_MB_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
            }
        }

        MagmaCoreThermalLogic.StepResult step = MagmaCoreThermalLogic.step(
                temperatureK, scramCooldownTicks, heating, heating, coolant);
        temperatureK = step.temperatureK();
        scramCooldownTicks = step.scramCooldownTicks();
        overclock = step.overclock();
        active = step.forging();
        if (step.scramTriggered()) {
            onScram(serverLevel);
        } else if (scramCooldownTicks > 0 && scramCooldownTicks % 10 == 0) {
            ventPlume(serverLevel, 6, 0.06D);
        }
    }

    /** Emergency dump: loud vent and a steam burst, never a block break. */
    private void onScram(ServerLevel serverLevel) {
        double x = worldPosition.getX() + 0.5D;
        double y = worldPosition.getY() + 1.5D;
        double z = worldPosition.getZ() + 0.5D;
        serverLevel.playSound(null, worldPosition, ModSounds.SHOCKWAVE_BLAST.get(),
                SoundSource.BLOCKS, 1.0F, 0.75F);
        serverLevel.playSound(null, worldPosition, ModSounds.STEAM_PUFF.get(),
                SoundSource.BLOCKS, 1.0F, 0.65F);
        serverLevel.sendParticles(ModParticles.STEAM_JET.get(), x, y, z,
                60, 1.4D, 1.0D, 1.4D, 0.16D);
        serverLevel.sendParticles(ModParticles.PRESSURE_RING.get(), x, y, z,
                24, 1.2D, 0.2D, 1.2D, 0.06D);
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(), x, y, z,
                30, 1.0D, 1.2D, 1.0D, 0.04D);
        setChanged();
    }

    private void ventPlume(ServerLevel serverLevel, int count, double speed) {
        serverLevel.sendParticles(ModParticles.STEAM_WISP.get(),
                worldPosition.getX() + 0.5D, worldPosition.getY() + 2.4D, worldPosition.getZ() + 0.5D,
                count, 0.4D, 0.4D, 0.4D, speed);
    }

    private void produceOutput() {
        if (outputTank.getSpace() <= 0) {
            return;
        }
        int amount = Math.min(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK, outputTank.getSpace());
        outputTank.fill(new FluidStack(ModFluids.SUPERHEATED_STEAM.get(), amount),
                IFluidHandler.FluidAction.EXECUTE);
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
        int baseDuration = Math.max(1, recipe.durationTicks());
        forgeDuration = MoltaConfig.scaleDurationPercent(baseDuration, MoltaConfig.coreForgingTimePercent());
        steamTank.drain(recipe.steamPerTick(), IFluidHandler.FluidAction.EXECUTE);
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

    // --------------------------------------------------------------- output

    private void pushOutput(ServerLevel serverLevel) {
        int remaining = Math.min(MagmaCoreThermalLogic.STEAM_OUTPUT_MB_PER_TICK, outputTank.getFluidAmount());
        if (remaining <= 0) {
            return;
        }
        FluidStack stored = outputTank.getFluidInTank(0);
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                return;
            }
            IFluidHandler dest = neighborHandler(dir, serverLevel);
            if (dest == null || dest == externalHandler) {
                continue;
            }
            FluidStack offer = stored.copy();
            offer.setAmount(remaining);
            int accepted = dest.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            offer.setAmount(accepted);
            int moved = dest.fill(offer, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                outputTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
            }
        }
    }

    private IFluidHandler neighborHandler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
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

    @Override
    public void onLoad() {
        super.onLoad();
        animation.onServerLoad();
    }

    // ----------------------------------------------------------------- NBT

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("Inventory", inventory.serializeNBT(provider));
        tag.put("SteamTank", steamTank.writeToNBT(provider, new CompoundTag()));
        tag.put("FuelTank", fuelTank.writeToNBT(provider, new CompoundTag()));
        tag.put("CoolantTank", coolantTank.writeToNBT(provider, new CompoundTag()));
        tag.put("WaterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("TemperatureK", temperatureK);
        tag.putInt("ScramCooldown", scramCooldownTicks);
        tag.putInt("ForgeProgress", forgeProgress);
        if (lastForgeRecipeId != null) {
            tag.putString("ForgeRecipe", lastForgeRecipeId.toString());
        }
        tag.putBoolean("Active", active);
        tag.putBoolean("Overclock", overclock);
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));
        }
        if (tag.contains("SteamTank")) {
            steamTank.readFromNBT(provider, tag.getCompound("SteamTank"));
        }
        if (tag.contains("FuelTank")) {
            fuelTank.readFromNBT(provider, tag.getCompound("FuelTank"));
        } else if (tag.contains("BlazeTank")) {
            fuelTank.readFromNBT(provider, tag.getCompound("BlazeTank"));
        }
        if (tag.contains("CoolantTank")) {
            coolantTank.readFromNBT(provider, tag.getCompound("CoolantTank"));
        }
        if (tag.contains("WaterTank")) {
            waterTank.readFromNBT(provider, tag.getCompound("WaterTank"));
        }
        if (tag.contains("OutputTank")) {
            outputTank.readFromNBT(provider, tag.getCompound("OutputTank"));
        }
        temperatureK = tag.contains("TemperatureK")
                ? tag.getInt("TemperatureK")
                : Math.max(MagmaCoreThermalLogic.AMBIENT_K, tag.getInt("RenderTempK"));
        scramCooldownTicks = tag.getInt("ScramCooldown");
        forgeProgress = tag.getInt("ForgeProgress");
        lastForgeRecipeId = tag.contains("ForgeRecipe")
                ? ResourceLocation.tryParse(tag.getString("ForgeRecipe")) : null;
        active = tag.getBoolean("Active");
        lastActiveSync = active;
        overclock = tag.getBoolean("Overclock");
        animation.loadDeployTag(tag);
    }

    /** Lightweight render/HUD update tag instead of the full tank inventory. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", active);
        tag.putBoolean("Overclock", overclock);
        tag.putInt("TempK", temperatureK);
        tag.putInt("Scram", scramCooldownTicks);
        tag.putInt("SteamIn", steamTank.getFluidAmount());
        tag.putInt("Fuel", fuelTank.getFluidAmount());
        tag.putInt("Coolant", coolantTank.getFluidAmount());
        tag.putInt("Water", waterTank.getFluidAmount());
        tag.putInt("Output", outputTank.getFluidAmount());
        tag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, animation.isDeployFinished());
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        active = tag.getBoolean("Active");
        overclock = tag.getBoolean("Overclock");
        temperatureK = tag.contains("TempK") ? tag.getInt("TempK") : MagmaCoreThermalLogic.AMBIENT_K;
        scramCooldownTicks = tag.getInt("Scram");
        animation.loadDeployTag(tag);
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

    // ------------------------------------------------------- fluid handling

    /**
     * Controller capability view: steam / fuel / coolant / water fill the
     * matching supply tank and the superheated-steam output is drain-only.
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
            if (tank == 4) {
                return false;
            }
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
            return outputTank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return outputTank.drain(maxDrain, action);
        }

        private FluidTank tankFluid(int tank) {
            return switch (tank) {
                case 0 -> steamTank;
                case 1 -> fuelTank;
                case 2 -> coolantTank;
                case 3 -> waterTank;
                default -> outputTank;
            };
        }

        private FluidTank fillTarget(Fluid fluid) {
            if (fluid == ModFluids.SUPERHEATED_STEAM.get() || fluid == ModFluids.STEAM.get()) {
                return steamTank;
            }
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
    }
}
