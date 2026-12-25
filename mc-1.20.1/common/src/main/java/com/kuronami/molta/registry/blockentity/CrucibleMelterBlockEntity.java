package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.machine.MachinePlacementSupport;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.MeltingRecipeInput;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CrucibleMelterBlock;
import com.kuronami.molta.registry.menu.CrucibleMelterMenu;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Crucible melter: melts one input item into the molten output tank
 * (144 mB-class recipes) at 24 mB/t steam. The output tank is drainable
 * from outside; the steam tank is fill-only.
 */
public class CrucibleMelterBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 24;
    public static final int BASE_TICKS = 80;
    public static final int TANK_CAPACITY_MB = 4000;

    private static final int[] MODULE_SLOTS = {1, 2, 3};

    private final MachineAnimation<CrucibleMelterBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private final MoltaFluidTank outputTank = new MoltaFluidTank(TANK_CAPACITY_MB, stack -> !isSteam(stack));
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private final MoltaFluidHandler combinedFluidHandler = new CombinedFluidHandler();

    private int progress;
    private int effectiveTicks = BASE_TICKS;
    @Nullable
    private MeltingRecipe currentRecipe;

    public CrucibleMelterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRUCIBLE_MELTER.get(), pos, state, 4);
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 1) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        return true;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == 0;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return false;
    }

    @Override
    protected int[] outputSlots() {
        return new int[0];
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
        return CrucibleMelterBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(CrucibleMelterBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    public MoltaFluidTank getOutputTank() {
        return outputTank;
    }

    public int getOutputAmount() {
        return outputTank.getFluidAmount();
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

    private boolean canHoldOutput(MoltaFluidStack out) {
        if (out.isEmpty()) {
            return true;
        }
        MoltaFluidStack current = outputTank.getFluidInTank(0);
        if (current.isEmpty()) {
            return out.getAmount() <= TANK_CAPACITY_MB;
        }
        return current.isFluidEqual(out) && current.getAmount() + out.getAmount() <= TANK_CAPACITY_MB;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        if (level instanceof ServerLevel serverLevel) {
            pushFluidToAdjacentPipes(serverLevel, outputTank, FluidPipeBlockEntity.MAX_FLOW_MB_PER_TICK);
            if (tickCount % 5 == 0) {
                suckTopItemEntities(serverLevel);
            }
        }
        ItemStack input = inventory.getStackInSlot(0);
        if (input.isEmpty()) {
            currentRecipe = null;
            if (!retainProgressAcrossIdle()) {
                progress = 0;
                effectiveTicks = BASE_TICKS;
            }
            setActive(false);
            return;
        }
        Optional<MeltingRecipe> found = level.getRecipeManager()
                .getRecipeFor(ModRecipeTypes.MELTING.get(), new MeltingRecipeInput(input), level);
        if (found.isEmpty()) {
            currentRecipe = null;
            if (!retainProgressAcrossIdle()) {
                progress = 0;
                effectiveTicks = BASE_TICKS;
            }
            setActive(false);
            return;
        }
        MeltingRecipe recipe = found.get();
        currentRecipe = recipe;
        effectiveTicks = effectiveTicksFor(recipe.getTicks());
        int batch = availableBatches(0, 1);
        MoltaFluidStack batchOutput = scaledFluid(recipe.getOutput(), batch);
        if (batch <= 0 || !canHoldOutput(batchOutput)) {
            setActive(false);
            return;
        }
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            int filled = outputTank.fill(batchOutput, MoltaFluidHandler.FluidAction.EXECUTE);
            if (filled < batchOutput.getAmount()) {
                progress = effectiveTicks;
                setActive(false);
                return;
            }
            consumeFromSlot(0, batch);
            MoltaSoundCues.playMoltenPour(level, worldPosition, SoundSource.BLOCKS, 0.50F, 1.0F);
            progress = 0;
            setChanged();
        }
    }

    private void suckTopItemEntities(ServerLevel serverLevel) {
        ItemStack existing = inventory.getStackInSlot(0);
        if (!existing.isEmpty() && existing.getCount() >= Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(0))) {
            return;
        }
        var cells = MachinePlacementSupport.occupiedPositions(worldPosition, machineFacing(), footprint());
        int maxY = Integer.MIN_VALUE;
        for (BlockPos cell : cells) {
            if (cell.getY() > maxY) {
                maxY = cell.getY();
            }
        }
        for (BlockPos cell : cells) {
            if (cell.getY() != maxY) {
                continue;
            }
            AABB topBox = new AABB(cell.getX(), cell.getY() + 0.85D, cell.getZ(),
                    cell.getX() + 1.0D, cell.getY() + 1.5D, cell.getZ() + 1.0D);
            for (ItemEntity itemEntity : serverLevel.getEntitiesOfClass(ItemEntity.class, topBox)) {
                if (!itemEntity.isAlive() || itemEntity.hasPickUpDelay() || itemEntity.getItem().isEmpty()) {
                    continue;
                }
                ItemStack stack = itemEntity.getItem();
                if (serverLevel.getRecipeManager()
                        .getRecipeFor(ModRecipeTypes.MELTING.get(), new MeltingRecipeInput(stack), serverLevel)
                        .isEmpty()) {
                    continue;
                }
                ItemStack remainder = inventory.insertItem(0, stack.copy(), false);
                int inserted = stack.getCount() - remainder.getCount();
                if (inserted <= 0) {
                    continue;
                }
                double px = itemEntity.getX();
                double py = itemEntity.getY() + 0.1D;
                double pz = itemEntity.getZ();
                if (remainder.isEmpty()) {
                    itemEntity.discard();
                } else {
                    itemEntity.setItem(remainder);
                }
                serverLevel.sendParticles(ModParticles.MOLTEN_DROP.get(), px, py, pz,
                        2, 0.10D, 0.08D, 0.10D, 0.02D);
                serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(), px, py, pz,
                        3, 0.15D, 0.10D, 0.15D, 0.04D);
                setChanged();
                ItemStack updated = inventory.getStackInSlot(0);
                if (!updated.isEmpty() && updated.getCount() >= Math.min(updated.getMaxStackSize(), inventory.getSlotLimit(0))) {
                    return;
                }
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
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new CrucibleMelterMenu(windowId, playerInventory, CrucibleMelterBlockEntity.this);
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

    public MachineAnimation<CrucibleMelterBlockEntity> animation() {
        return animation;
    }

    private static final int FLUID_SYNC_STEP_MB = 125;

    @Override
    protected void syncMachineFluids(ServerLevel serverLevel) {
        MoltaFluidStack current = outputTank.getFluidInTank(0);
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.put("OutputTank", outputTank.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("OutputTank")) {
            outputTank.readFromNBT(tag.getCompound("OutputTank"));
        }
        MoltaFluidStack loaded = outputTank.getFluidInTank(0);
        lastSyncedFluid = loaded.isEmpty() ? null : loaded.getFluid();
        lastSyncedAmount = loaded.getAmount();
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    /** Tank 0: steam (fill-only). Tank 1: molten output (drain-only). */
    private final class CombinedFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            if (tank == 0) {
                return steamTank.getFluidInTank(0);
            }
            return tank == 1 ? outputTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            if (tank == 0) {
                return isSteam(stack);
            }
            return false;
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isSteam(resource)) {
                return 0;
            }
            return steamTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || isSteam(resource)) {
                return MoltaFluidStack.EMPTY;
            }
            return outputTank.drain(resource, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return outputTank.drain(maxDrain, action);
        }

        @Override
        public Object captureSnapshot() {
            return com.kuronami.molta.transfer.MoltaFluidSnapshots.capture(steamTank, outputTank);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.restore(snapshot, steamTank, outputTank);
        }

        @Override
        public void onFinalCommit() {
            com.kuronami.molta.transfer.MoltaFluidSnapshots.commit(steamTank, outputTank);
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
            for (Vec3i offset : CrucibleMelterBlock.FOOTPRINT.worldOffsets(dir)) {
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
