package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.CoolingJacketBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;

import javax.annotation.Nullable;

/**
 * Cooling jacket: holds coolant and faces one machine cell. While that
 * machine is running, the jacket drains {@link #COOLANT_PER_TICK} mB of
 * coolant per tick (the machine then draws less steam); otherwise it draws
 * nothing.
 */
public class CoolingJacketBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int COOLANT_PER_TICK = 2;
    public static final int TANK_CAPACITY_MB = 4000;

    private final MachineAnimation<CoolingJacketBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this),
                    this::isWorking, () -> 0);

    private final MoltaFluidTank coolantTank = new MoltaFluidTank(TANK_CAPACITY_MB,
            stack -> !stack.isEmpty() && stack.getFluid() == ModFluids.COOLANT_FLUID.get());
    private final MoltaFluidHandler externalFluidHandler = new FillOnlyFluidHandler();
    private boolean working;

    public CoolingJacketBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COOLING_JACKET.get(), pos, state);
    }

    public boolean isWorking() {
        return working;
    }

    public MoltaFluidTank getCoolantTank() {
        return coolantTank;
    }

    public int getCoolantAmount() {
        return coolantTank.getFluidAmount();
    }

    public MoltaFluidHandler externalFluidHandler() {
        return externalFluidHandler;
    }

    /** True while this jacket is actively cooling the given machine cell. */
    public boolean isProvidingCoolingTo(BlockPos machinePos) {
        if (!working || machinePos == null) {
            return false;
        }
        Direction facing = getBlockState().getValue(CoolingJacketBlock.FACING);
        return worldPosition.relative(facing).equals(machinePos);
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel)) {
            return;
        }
        boolean now = computeAndDrain();
        if (now != working) {
            working = now;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Recomputes the work state immediately (hammer rotation). */
    public void refreshTarget() {
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean now = computeAndDrain();
        if (now != working) {
            working = now;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /**
     * Drains coolant when the faced machine is running.
     *
     * @return whether cooling is being provided this tick
     */
    private boolean computeAndDrain() {
        if (coolantTank.getFluidAmount() < COOLANT_PER_TICK) {
            return false;
        }
        if (!(resolveTargetMachine() instanceof AbstractSteamProcessingBlockEntity machine)
                || !machine.isActive()) {
            return false;
        }
        MoltaFluidStack drained = coolantTank.drain(new MoltaFluidStack(ModFluids.COOLANT_FLUID.get(), COOLANT_PER_TICK),
                MoltaFluidHandler.FluidAction.EXECUTE);
        if (!drained.isEmpty()) {
            setChanged();
        }
        return true;
    }

    @Nullable
    private IMoltaMachine resolveTargetMachine() {
        Direction facing = getBlockState().getValue(CoolingJacketBlock.FACING);
        BlockPos targetPos = worldPosition.relative(facing);
        if (level == null || !level.isLoaded(targetPos)) {
            return null;
        }
        BlockEntity target = level.getBlockEntity(targetPos);
        if (target == null && level.getBlockState(targetPos).getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(targetPos, level.getBlockState(targetPos));
            if (level.isLoaded(masterPos)) {
                target = level.getBlockEntity(masterPos);
            }
        }
        return target instanceof IMoltaMachine machine ? machine : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<CoolingJacketBlockEntity> animation() {
        return animation;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        animation.onServerLoad();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        coolantTank.save(output.child("CoolantTank"));
        output.putBoolean("Working", working);
        output.putBoolean("Deployed", true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("CoolantTank").ifPresent(coolantTank::load);
        working = input.getBooleanOr("Working", false);
        loadDeployTag(input);
    }

    private void loadDeployTag(ValueInput input) {
        if (input.getBooleanOr(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, false)) {
            CompoundTag deployTag = new CompoundTag();
            deployTag.putBoolean(MachineAnimation.DeploySyncGate.TAG_DEPLOYED, true);
            animation.loadDeployTag(deployTag);
        }
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        animation.filterUpdateTag(tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Fill-only coolant view: pipes can push coolant in, never pull it out. */
    private final class FillOnlyFluidHandler implements MoltaFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            return tank == 0 ? coolantTank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return TANK_CAPACITY_MB;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            return tank == 0 && !stack.isEmpty() && stack.getFluid() == ModFluids.COOLANT_FLUID.get();
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.COOLANT_FLUID.get()) {
                return 0;
            }
            return coolantTank.fill(resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            return MoltaFluidStack.EMPTY;
        }

        @Override
        public Object captureSnapshot() {
            return coolantTank.captureSnapshot();
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            coolantTank.restoreSnapshot(snapshot);
        }

        @Override
        public void onFinalCommit() {
            coolantTank.onFinalCommit();
        }
    }
}
