package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.FluidBottlerBlock;
import com.kuronami.molta.registry.menu.FluidBottlerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Fluid bottler: transfers fluid between its internal tank and a container.
 * Fill mode fills an input container from the tank; drain mode empties an
 * input container into the tank and pushes the tank fluid into adjacent fluid
 * pipes while drain mode is selected.
 *
 * <p>Inventory: slot 0 input, slot 1 output, slots 2-4 upgrade modules.
 */
public class FluidBottlerBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 12;
    public static final int BASE_TICKS = 20;
    public static final int TANK_CAPACITY_MB = 8000;
    /** Water exchanged by the bottled-water shortcut. */
    public static final int WATER_BOTTLE_MB = 250;

    private static final int[] OUTPUT_SLOTS = {1};
    private static final int[] MODULE_SLOTS = {2, 3, 4};
    private static final int FLUID_SYNC_STEP_MB = 125;

    private final MachineAnimation<FluidBottlerBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank fluidTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> isProcessFluid(stack)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();
    private final MoltaItemHandler externalItemHandler;
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;

    private boolean drainMode;
    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public FluidBottlerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_BOTTLER.get(), pos, state, 5);
        this.externalItemHandler = new ContainerRestrictedItemHandler(super.externalItemHandler());
    }

    /** Non-steam fluids accepted by the process tank. */
    private static boolean isProcessFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && !isSteam(stack) && stack.getFluid() != ModFluids.SUPERHEATED_STEAM.get();
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 2) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        if (slot == 0) {
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                return false;
            }
            return stack.getItem().canFitInsideContainerItems();
        }
        return true;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    private static boolean isAllowedExternalContainer(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(Items.GLASS_BOTTLE)
                || stack.is(Items.POTION)
                || MoltaTransfer.get().findItemFluid(stack) != null;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == 0;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == 1;
    }

    @Override
    protected int[] outputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public SteamPressureLogic.Profile pressureProfile() {
        return SteamPressureLogic.Profile.PRECISION;
    }

    @Override
    public int baseSteamPerTick() {
        return BASE_STEAM_PER_TICK;
    }

    @Override
    protected MachineFootprint footprint() {
        return FluidBottlerBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(FluidBottlerBlock.FACING);
    }

    public MoltaFluidTank getFluidTank() {
        return fluidTank;
    }

    public int getFluidAmount() {
        return fluidTank.getFluidAmount();
    }

    public boolean isDrainMode() {
        return drainMode;
    }

    /** Flips between fill and drain mode, resetting any work in progress. */
    public void toggleDrainMode() {
        drainMode = !drainMode;
        progress = 0;
        effectiveTicks = BASE_TICKS;
        setActive(false);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    @Override
    protected int progressValue() {
        return progress;
    }

    @Override
    protected int effectiveTicksValue() {
        return effectiveTicks;
    }

    @Override
    public MoltaFluidHandler externalFluidHandler() {
        return combinedFluidHandler;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        if (drainMode && level instanceof ServerLevel serverLevel) {
            pushFluidToAdjacentPipes(serverLevel, fluidTank, FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
        }
        ItemStack input = inventory.getStackInSlot(0);
        if (input.isEmpty()) {
            resetWork();
            setActive(false);
            return;
        }
        ItemStack singleCopy = input.copyWithCount(1);
        ItemStack simulated = simulateTransfer(singleCopy);
        if (simulated.isEmpty()) {
            resetWork();
            setActive(false);
            return;
        }
        if (!canFitInOutputs(simulated)) {
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            ItemStack result = executeTransfer(singleCopy);
            if (result.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            ItemStack remainder = insertIntoOutputs(result);
            if (!remainder.isEmpty()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, 1);
            progress = 0;
            setChanged();
        }
    }

    private void resetWork() {
        progress = 0;
        effectiveTicks = BASE_TICKS;
    }

    private static boolean isWaterBottle(ItemStack stack) {
        if (!stack.is(Items.POTION)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.is(Potions.WATER);
    }

    private boolean hasWaterForBottle() {
        MoltaFluidStack fluid = fluidTank.getFluidInTank(0);
        return !fluid.isEmpty() && fluid.getFluid() == Fluids.WATER && fluidTank.getFluidAmount() >= WATER_BOTTLE_MB;
    }

    /** Returns the resulting output stack without changing the tank or input, or empty if nothing applies. */
    private ItemStack simulateTransfer(ItemStack singleCopy) {
        if (!drainMode) {
            if (singleCopy.is(Items.GLASS_BOTTLE)) {
                return hasWaterForBottle()
                        ? PotionContents.createItemStack(Items.POTION, Potions.WATER) : ItemStack.EMPTY;
            }
            return MoltaTransfer.get().tryFillContainer(singleCopy, fluidTank, Integer.MAX_VALUE, null, false)
                    .orElse(ItemStack.EMPTY);
        }
        if (isWaterBottle(singleCopy)) {
            MoltaFluidStack water = new MoltaFluidStack(Fluids.WATER, WATER_BOTTLE_MB);
            return fluidTank.fill(water, MoltaFluidHandler.FluidAction.SIMULATE) >= WATER_BOTTLE_MB
                    ? new ItemStack(Items.GLASS_BOTTLE) : ItemStack.EMPTY;
        }
        return MoltaTransfer.get().tryEmptyContainer(singleCopy, fluidTank, Integer.MAX_VALUE, null, false)
                .orElse(ItemStack.EMPTY);
    }

    /** Performs the transfer and returns the resulting output stack, or empty on failure. */
    private ItemStack executeTransfer(ItemStack singleCopy) {
        if (!drainMode) {
            if (singleCopy.is(Items.GLASS_BOTTLE)) {
                MoltaFluidStack drained = fluidTank.drain(new MoltaFluidStack(Fluids.WATER, WATER_BOTTLE_MB),
                        MoltaFluidHandler.FluidAction.EXECUTE);
                return drained.getAmount() >= WATER_BOTTLE_MB && drained.getFluid() == Fluids.WATER
                        ? PotionContents.createItemStack(Items.POTION, Potions.WATER) : ItemStack.EMPTY;
            }
            return MoltaTransfer.get().tryFillContainer(singleCopy, fluidTank, Integer.MAX_VALUE, null, true)
                    .orElse(ItemStack.EMPTY);
        }
        if (isWaterBottle(singleCopy)) {
            MoltaFluidStack water = new MoltaFluidStack(Fluids.WATER, WATER_BOTTLE_MB);
            int filled = fluidTank.fill(water, MoltaFluidHandler.FluidAction.EXECUTE);
            return filled >= WATER_BOTTLE_MB ? new ItemStack(Items.GLASS_BOTTLE) : ItemStack.EMPTY;
        }
        return MoltaTransfer.get().tryEmptyContainer(singleCopy, fluidTank, Integer.MAX_VALUE, null, true)
                .orElse(ItemStack.EMPTY);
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
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new FluidBottlerMenu(windowId, playerInventory, FluidBottlerBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<FluidBottlerBlockEntity> animation() {
        return animation;
    }

    @Override
    protected ItemStack getDisplayStack() {
        ItemStack in = inventory.getStackInSlot(0);
        return in.isEmpty() ? inventory.getStackInSlot(1) : in;
    }

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        MoltaFluidStack current = fluidTank.getFluidInTank(0);
        Fluid fluid = current.isEmpty() ? null : current.getFluid();
        int amount = current.getAmount();
        boolean emptyFlipped = (amount == 0) != (lastSyncedAmount == 0);
        if (fluid != lastSyncedFluid || emptyFlipped
                || Math.abs(amount - lastSyncedAmount) >= FLUID_SYNC_STEP_MB) {
            lastSyncedFluid = fluid;
            lastSyncedAmount = amount;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putBoolean("DrainMode", drainMode);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.put("FluidTank", fluidTank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        drainMode = tag.getBoolean("DrainMode");
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("FluidTank")) {
            fluidTank.readFromNBT(provider, tag.getCompound("FluidTank"));
        }
        MoltaFluidStack loaded = fluidTank.getFluidInTank(0);
        lastSyncedFluid = loaded.isEmpty() ? null : loaded.getFluid();
        lastSyncedAmount = loaded.getAmount();
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /**
     * Tank 0: base steam tank (fill-only). Tank 1: process fluid tank
     * (fill and drain for any non-steam, non-superheated fluid).
     */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> steamTank.getFluidInTank(0);
                case 1 -> fluidTank.getFluidInTank(0);
                default -> MoltaFluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? steamCapacityMb : TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return switch (tank) {
                case 0 -> isSteamTankFluid(stack);
                case 1 -> isProcessFluid(stack);
                default -> false;
            };
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            if (isSteamTankFluid(resource)) {
                return steamTank.fill(resource, action);
            }
            if (isSteam(resource) || resource.getFluid() == ModFluids.SUPERHEATED_STEAM.get()) {
                return 0;
            }
            if (drainMode) {
                return 0;
            }
            return fluidTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isProcessFluid(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return fluidTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return fluidTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, fluidTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, fluidTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, fluidTank);
        }
    }

    /** External item view that only accepts bottles, potions and fluid containers into the input slot. */
    private final class ContainerRestrictedItemHandler implements MoltaItemHandler {
        private final MoltaItemHandler delegate;

        private ContainerRestrictedItemHandler(MoltaItemHandler delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return delegate.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot == 0 && !isAllowedExternalContainer(stack)) {
                return stack;
            }
            return delegate.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return delegate.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return delegate.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && isAllowedExternalContainer(stack) && delegate.isItemValid(slot, stack);
        }

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(delegate);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, delegate);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(delegate);
        }
    }
}
