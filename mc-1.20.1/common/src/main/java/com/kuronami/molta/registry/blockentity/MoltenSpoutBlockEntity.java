package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.phys.AABB;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.MoltenTroughLogic;
import com.kuronami.molta.logic.SpoutSurfaceLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.MoltenSpoutBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;

import javax.annotation.Nullable;

import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Batch spout: pulls hot fluid from the block behind it (36 mB/t) into a
 * 288 mB buffer, then pours a 144 mB batch at 12 mB/t into the first
 * accepting receiver 1-5 blocks below. A solid non-receiver stops the
 * scan, so fluid is never poured onto the world.
 */
public class MoltenSpoutBlockEntity extends BlockEntity {

    private static final int PULL_PER_TICK_MB = 36;

    private final MoltaFluidTank tank = new MoltaFluidTank(MoltenTroughLogic.SPOUT_CAPACITY_MB,
            stack -> MoltenTroughBlockEntity.isHotFluid(stack)) {
        @Override
        protected void onContentsChanged() {
            super.onContentsChanged();
            onTankChanged();
        }
    };

    private MoltaFluidStack renderFluid = MoltaFluidStack.EMPTY;
    private boolean pouring;
    private int remainingBatch;
    private int ticksSinceInflow = 100000;
    @Nullable
    private BlockPos targetPos;
    private int pourDistance;
    private float targetSurfaceY = SpoutSurfaceLogic.FALLBACK_SURFACE_Y;

    public MoltenSpoutBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MOLTEN_SPOUT.get(), pos, state);
    }

    public MoltaFluidTank getTank() {
        return tank;
    }

    public int getBufferAmount() {
        return tank.getFluidAmount();
    }

    public boolean isPouring() {
        return pouring;
    }

    public MoltaFluidStack getRenderFluid() {
        return renderFluid;
    }

    @Nullable
    public BlockPos getTargetPos() {
        return targetPos;
    }

    public int getPourDistance() {
        return pourDistance;
    }

    /** Block-relative surface height of the pour target last resolved on the server. */
    public float getTargetSurfaceY() {
        return targetSurfaceY;
    }

    public MoltenTroughLogic.TankState snapshot() {
        MoltaFluidStack fluid = tank.getFluidInTank(0);
        String id = "";
        if (!fluid.isEmpty()) {
            var key = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
            id = key != null ? key.toString() : "";
        }
        return new MoltenTroughLogic.TankState(id, fluid.getAmount(),
                MoltenTroughLogic.SPOUT_CAPACITY_MB, true);
    }

    /** Called when a neighbouring trough pushed fluid into the buffer. */
    public void onExternalInflow() {
        ticksSinceInflow = 0;
    }

    public void serverTick() {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide) {
            return;
        }
        boolean inflow = pullFromBack();

        if (inflow) {
            ticksSinceInflow = 0;
        } else {
            ticksSinceInflow = Math.min(100000, ticksSinceInflow + 1);
        }

        if (tank.getFluidAmount() > 0) {
            renderFluid = tank.getFluid().copy();
        }

        BlockPos found = null;
        int foundDistance = 0;
        if (tank.getFluidAmount() > 0) {
            ScanResult scan = scanTarget();
            found = scan.pos();
            foundDistance = scan.distance();
        }

        if (pouring) {
            if (found == null || !found.equals(targetPos)) {
                cancelBatch();
            } else {
                pourTick(found);
            }
        } else if (found != null
                && MoltenTroughLogic.shouldStartSpoutBatch(tank.getFluidAmount(), ticksSinceInflow)) {
            targetPos = found;
            pourDistance = foundDistance;
            remainingBatch = Math.min(tank.getFluidAmount(), MoltenTroughLogic.SPOUT_BATCH_THRESHOLD_MB);
            pouring = true;
            setPouringState(true);
            updateTargetSurfaceY(lvl, found);
            MoltaSoundCues.playMoltenPour(lvl, worldPosition, SoundSource.BLOCKS, 0.50F, 1.0F);
            pourTick(found);
        }
    }

    private record ScanResult(@Nullable BlockPos pos, int distance) {
    }

    private ScanResult scanTarget() {
        Level lvl = level;
        MoltaFluidStack buffered = tank.getFluidInTank(0);
        if (buffered.isEmpty()) {
            return new ScanResult(null, 0);
        }
        for (int d = 1; d <= MoltenTroughLogic.SPOUT_MAX_DROP_BLOCKS; d++) {
            BlockPos candidate = worldPosition.below(d);
            if (!lvl.isLoaded(candidate)) {
                return new ScanResult(null, 0);
            }
            MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(lvl, candidate, Direction.UP);
            if (handler != null) {
                MoltaFluidStack probe = buffered.copyWithAmount(Math.min(
                        MoltenTroughLogic.SPOUT_POUR_RATE_MB_PER_TICK, buffered.getAmount()));
                if (handler.fill(probe, MoltaFluidHandler.FluidAction.SIMULATE) > 0) {
                    return new ScanResult(candidate, d);
                }
            }
            BlockState state = lvl.getBlockState(candidate);
            if (!state.isAir()) {
                return new ScanResult(null, 0); // Solid non-receiver: stop, never pour here.
            }
        }
        return new ScanResult(null, 0);
    }

    private void pourTick(BlockPos target) {
        Level lvl = level;
        MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(lvl, target, Direction.UP);
        if (handler == null) {
            cancelBatch();
            return;
        }
        int want = Math.min(MoltenTroughLogic.SPOUT_POUR_RATE_MB_PER_TICK,
                Math.min(remainingBatch, tank.getFluidAmount()));
        if (want <= 0) {
            finishBatch();
            return;
        }
        MoltaFluidStack probe = tank.getFluidInTank(0).copyWithAmount(want);
        int accepted = handler.fill(probe, MoltaFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            cancelBatch();
            return;
        }
        MoltaFluidStack drained = tank.drain(Math.min(want, accepted), MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            finishBatch();
            return;
        }
        int filled = handler.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE);
        remainingBatch -= filled;
        if (filled > 0) {
            notifyFoundrySurgeReceiver(lvl, target);
        }
        updateTargetSurfaceY(lvl, target);
        if (lvl instanceof ServerLevel serverLevel) {
            float splashY = SpoutSurfaceLogic.splashWorldY(target.getY(), targetSurfaceY);
            serverLevel.sendParticles(ModParticles.MOLTEN_DROP.get(),
                    target.getX() + 0.5, splashY, target.getZ() + 0.5,
                    2, 0.08, 0.05, 0.08, 0.0);
            serverLevel.sendParticles(ModParticles.FORGE_SPARK.get(),
                    target.getX() + 0.5, splashY, target.getZ() + 0.5,
                    1, 0.15, 0.05, 0.15, 0.03);
        }
        if (remainingBatch <= 0 || tank.getFluidAmount() <= 0) {
            finishBatch();
        }
    }

    private void updateTargetSurfaceY(Level lvl, BlockPos target) {
        float resolved = resolveTargetSurfaceY(lvl, target);
        if (Math.abs(resolved - targetSurfaceY) >= 0.02f) {
            targetSurfaceY = resolved;
            setChanged();
            if (!lvl.isClientSide) {
                lvl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /**
     * Block-relative fluid surface height of a pour target, resolving machine
     * parts to their controller and matching each receiver's rendered fluid
     * level. Unknown receivers fall back to their shape's top face.
     */
    public static float resolveTargetSurfaceY(Level lvl, BlockPos target) {
        if (lvl == null || target == null || !lvl.isLoaded(target)) {
            return SpoutSurfaceLogic.FALLBACK_SURFACE_Y;
        }
        BlockState targetState = lvl.getBlockState(target);
        BlockPos controllerPos = target;
        if (targetState.getBlock() instanceof MachinePartBlock) {
            BlockPos master = MachineFootprint.masterPos(target, targetState);
            if (lvl.isLoaded(master)) {
                controllerPos = master;
            }
        }
        BlockEntity be = lvl.getBlockEntity(controllerPos);
        int deltaY = target.getY() - controllerPos.getY();
        if (be instanceof MoltenTroughBlockEntity trough) {
            return SpoutSurfaceLogic.troughSurfaceY(trough.getAmount(),
                    MoltenTroughLogic.TROUGH_CAPACITY_MB);
        }
        if (be instanceof CastingStamperBlockEntity) {
            return SpoutSurfaceLogic.castingStamperSurfaceY(deltaY);
        }
        if (be instanceof AlloyMixerBlockEntity) {
            return SpoutSurfaceLogic.alloyMixerSurfaceY(deltaY);
        }
        if (be instanceof LargeBronzeTankBlockEntity tank) {
            return SpoutSurfaceLogic.largeBronzeTankSurfaceY(tank.getFluidAmount(),
                    LargeBronzeTankBlockEntity.CAPACITY_MB, deltaY);
        }
        if (be instanceof MoltenSpoutBlockEntity) {
            return SpoutSurfaceLogic.chainedSpoutSurfaceY();
        }
        double shapeMaxY = targetState.getShape(lvl, target).max(Direction.Axis.Y);
        return SpoutSurfaceLogic.fallbackSurfaceY(shapeMaxY);
    }

    private static void notifyFoundrySurgeReceiver(Level lvl, BlockPos target) {
        BlockPos resolved = target;
        BlockState targetState = lvl.getBlockState(target);
        if (targetState.getBlock() instanceof MachinePartBlock) {
            resolved = MachineFootprint.masterPos(target, targetState);
            if (!lvl.isLoaded(resolved)) {
                return;
            }
        }
        BlockEntity be = lvl.getBlockEntity(resolved);
        if (be instanceof CastingStamperBlockEntity stamper) {
            stamper.notifyFoundrySurge();
        } else if (be instanceof AlloyMixerBlockEntity mixer) {
            mixer.notifyFoundrySurge();
        }
    }

    private void cancelBatch() {
        pouring = false;
        remainingBatch = 0;
        targetPos = null;
        pourDistance = 0;
        setPouringState(false);
        setChanged();
    }

    private void finishBatch() {
        pouring = false;
        remainingBatch = 0;
        targetPos = null;
        pourDistance = 0;
        setPouringState(false);
        setChanged();
    }

    private void setPouringState(boolean value) {
        Level lvl = level;
        if (lvl == null || lvl.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.getValue(MoltenSpoutBlock.POURING) != value) {
            lvl.setBlock(worldPosition, state.setValue(MoltenSpoutBlock.POURING, value),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    private boolean pullFromBack() {
        Level lvl = level;
        Direction facing = getBlockState().getValue(MoltenSpoutBlock.FACING);
        Direction back = facing.getOpposite();
        BlockPos backPos = worldPosition.relative(back);
        if (!lvl.isLoaded(backPos)) {
            return false;
        }
        if (lvl.getBlockEntity(backPos) instanceof MoltenTroughBlockEntity trough
                && trough.isGateClosed(facing)) {
            return false;
        }
        MoltaFluidHandler handler = MoltaTransfer.get().findBlockFluid(lvl, backPos, facing);
        if (handler == null) {
            return false;
        }
        MoltaFluidStack sim = handler.drain(PULL_PER_TICK_MB, MoltaFluidHandler.FluidAction.SIMULATE);
        if (sim.isEmpty() || !MoltenTroughBlockEntity.isHotFluid(sim)) {
            return false;
        }
        int accepted = tank.fill(sim, MoltaFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            return false;
        }
        MoltaFluidStack drained = handler.drain(sim.copyWithAmount(accepted), MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return false;
        }
        int filled = tank.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE);
        if (filled > 0 && lvl.getBlockEntity(backPos) instanceof MoltenTroughBlockEntity trough) {
            trough.markFlow();
            return true;
        }
        return filled > 0;
    }

    private void onTankChanged() {
        Level lvl = level;
        if (lvl == null) {
            return;
        }
        setChanged();
        if (!lvl.isClientSide) {
            if (!tank.isEmpty()) {
                renderFluid = tank.getFluid().copy();
            }
            lvl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** External view: the bottom nozzle face never accepts fluid from below. */
    public MoltaFluidHandler externalHandler(@Nullable Direction side) {
        if (side == Direction.DOWN) {
            return null;
        }
        return new MoltaFluidHandler() {
            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public MoltaFluidStack getFluidInTank(int t) {
                return t == 0 ? tank.getFluidInTank(0) : MoltaFluidStack.EMPTY;
            }

            @Override
            public int getTankCapacity(int t) {
                return t == 0 ? MoltenTroughLogic.SPOUT_CAPACITY_MB : 0;
            }

            @Override
            public boolean isFluidValid(int t, MoltaFluidStack stack) {
                return t == 0 && MoltenTroughBlockEntity.isHotFluid(stack) && tank.isFluidValid(t, stack);
            }

            @Override
            public int fill(MoltaFluidStack resource, FluidAction action) {
                if (side == Direction.DOWN || !isFluidValid(0, resource)) {
                    return 0;
                }
                return tank.fill(resource, action);
            }

            @Override
            public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
                if (side == Direction.DOWN) {
                    return MoltaFluidStack.EMPTY;
                }
                return tank.drain(resource, action);
            }

            @Override
            public MoltaFluidStack drain(int maxDrain, FluidAction action) {
                if (side == Direction.DOWN) {
                    return MoltaFluidStack.EMPTY;
                }
                return tank.drain(maxDrain, action);
            }

            @Override
            public Object captureSnapshot() {
                return tank.captureSnapshot();
            }

            @Override
            public void restoreSnapshot(Object snapshot) {
                tank.restoreSnapshot(snapshot);
            }

            @Override
            public void onFinalCommit() {
                tank.onFinalCommit();
            }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!tank.isEmpty()) {
            tag.put("Fluid", tank.getFluid().save());
        }
        tag.putInt("RemainingBatch", remainingBatch);
        tag.putInt("TicksSinceInflow", Math.min(ticksSinceInflow, 100000));
        tag.putFloat("PourSurfaceY", targetSurfaceY);
        if (pouring && targetPos != null) {
            tag.putLong("TargetPos", targetPos.asLong());
            tag.putInt("PourDistance", pourDistance);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Fluid")) {
            tank.setFluid(MoltaFluidStack.parseOptional(tag.getCompound("Fluid")));
        } else {
            tank.setFluid(MoltaFluidStack.EMPTY);
        }
        remainingBatch = Math.max(0, tag.getInt("RemainingBatch"));
        ticksSinceInflow = tag.contains("TicksSinceInflow") ? tag.getInt("TicksSinceInflow") : 100000;
        targetSurfaceY = tag.contains("PourSurfaceY")
                ? tag.getFloat("PourSurfaceY")
                : SpoutSurfaceLogic.FALLBACK_SURFACE_Y;
        if (tag.contains("TargetPos")) {
            targetPos = BlockPos.of(tag.getLong("TargetPos"));
            pourDistance = tag.getInt("PourDistance");
            pouring = remainingBatch > 0 && !tank.isEmpty();
        } else {
            targetPos = null;
            pourDistance = 0;
            pouring = false;
        }
        renderFluid = tank.isEmpty() ? MoltaFluidStack.EMPTY : tank.getFluid().copy();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public AABB getRenderBoundingBox() {
        var pos = this.getBlockPos();
        int drop = Math.max(1, this.getPourDistance());
        return new AABB(pos.getX(), pos.getY() - drop, pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0).inflate(1.0);
    }
}
