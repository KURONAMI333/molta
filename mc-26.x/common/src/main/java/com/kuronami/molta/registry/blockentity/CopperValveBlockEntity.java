package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CopperValveBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * Valve body and pool member. While OPEN it joins the segment pool on
 * both faces of its FACING axis (1,000 mB rated volume) and its handler
 * delegates straight to that pool. While closed it is a hard pool
 * boundary: it leaves the segment (its share is saved to NBT) and
 * every face reports empty and accepts nothing.
 */
public class CopperValveBlockEntity extends BlockEntity implements ISteamPoolMember {
    public static final int MAX_FLOW_MB_PER_TICK = 200;
    public static final int POOL_VOLUME_MB = 1000;

    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);
    private boolean powered;
    private MoltaFluidStack savedPoolShare = MoltaFluidStack.EMPTY;

    public CopperValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_VALVE.get(), pos, state);
    }

    public boolean isOpen() {
        return getBlockState().getValue(CopperValveBlock.OPEN);
    }

    /** Redstone edge: powered closes, unpowered opens. */
    public void onRedstoneChanged(boolean nowPowered) {
        if (nowPowered == powered) {
            return;
        }
        powered = nowPowered;
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        if (state.getValue(CopperValveBlock.OPEN) == nowPowered) {
            level.setBlock(worldPosition, state.setValue(CopperValveBlock.OPEN, !nowPowered), 3);
            MoltaSoundCues.playValveTurn(level, worldPosition, SoundSource.BLOCKS, 0.40F, 1.0F);
            if (level instanceof ServerLevel serverLevel) {
                SteamNetworkManager.get(serverLevel).markTopologyChanged(serverLevel, worldPosition);
            }
        }
        setChanged();
    }

    // ------------------------------------------------------------------
    // Pool membership
    // ------------------------------------------------------------------

    @Override
    public int getPoolRatedVolumeMb() {
        return POOL_VOLUME_MB;
    }

    @Override
    public boolean canConnectPool(Direction side) {
        return isOpen() && onAxis(side);
    }

    @Override
    public MoltaFluidStack getSavedPoolShare() {
        return savedPoolShare == null ? MoltaFluidStack.EMPTY : savedPoolShare.copy();
    }

    @Override
    public void setSavedPoolShare(MoltaFluidStack stack) {
        savedPoolShare = stack == null || stack.isEmpty() ? MoltaFluidStack.EMPTY : stack.copy();
    }

    @Override
    public void onPoolVisualSync(MoltaFluidStack displayFluid, int shareAmountMb) {
        // Valves render no fluid column; the pool share itself is the sync.
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        if (level instanceof ServerLevel serverLevel && isOpen()) {
            SteamNetworkManager.get(serverLevel).onMemberLoaded(serverLevel, worldPosition, this);
        }
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager.get(serverLevel).onMemberUnloaded(serverLevel, worldPosition, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
            boolean stillValveHere = serverLevel.isLoaded(worldPosition)
                    && serverLevel.getBlockState(worldPosition).getBlock() == getBlockState().getBlock();
            if (stillValveHere) {
                manager.onMemberUnloaded(serverLevel, worldPosition, this);
            } else {
                manager.onMemberRemoved(serverLevel, worldPosition, this);
            }
        }
        super.setRemoved();
    }

    private SteamSegment poolSegment() {
        return level instanceof ServerLevel serverLevel
                ? SteamNetworkManager.get(serverLevel).getSegment(serverLevel, worldPosition)
                : null;
    }

    private SteamSegment ensurePoolSegment() {
        return level instanceof ServerLevel serverLevel && isOpen()
                ? SteamNetworkManager.get(serverLevel).getOrCreateSegment(serverLevel, worldPosition)
                : null;
    }

    private MoltaFluidStack currentPoolShare() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            MoltaFluidStack share = segment.shareFor(worldPosition);
            savedPoolShare = share.isEmpty() ? MoltaFluidStack.EMPTY : share.copy();
            return share;
        }
        return savedPoolShare;
    }

    @Override
    public void syncMirrorFromPool() {
        SteamSegment segment = poolSegment();
        if (segment == null) {
            return;
        }
        MoltaFluidStack share = segment.shareFor(worldPosition);
        if (!MoltaFluidStack.isSameFluidSameComponents(share, savedPoolShare)) {
            savedPoolShare = share.isEmpty() ? MoltaFluidStack.EMPTY : share.copy();
            setChanged();
        }
    }

    public MoltaFluidHandler handler(@Nullable Direction side) {
        return new ValveHandler(side);
    }

    private boolean onAxis(@Nullable Direction side) {
        if (side == null) {
            return true;
        }
        Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
        return side == facing || side == facing.getOpposite();
    }

    private MoltaFluidHandler exitHandler(Direction entrySide) {
        if (level == null || !(level instanceof ServerLevel serverLevel) || !onAxis(entrySide)) {
            return null;
        }
        BlockFluidCache cache = caches.computeIfAbsent(entrySide,
                side -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(side.getOpposite()), side));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("Powered", powered);
        MoltaFluidStack share = currentPoolShare();
        if (!share.isEmpty()) {
            output.store("PoolFluid", MoltaFluidStack.CODEC, share);
            output.putInt("PoolAmount", share.getAmount());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        powered = input.getBooleanOr("Powered", false);
        if (input.child("PoolFluid").isPresent()) {
            MoltaFluidStack parsed = input.read("PoolFluid", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY);
            int amount = input.getIntOr("PoolAmount", parsed.getAmount());
            savedPoolShare = parsed.isEmpty() || amount <= 0
                    ? MoltaFluidStack.EMPTY : parsed.copyWithAmount(amount);
        } else {
            savedPoolShare = MoltaFluidStack.EMPTY;
        }
    }
    private final class ValveHandler implements MoltaFluidHandler {
        private final Direction side;
        private int txDepth;
        private boolean pendingChanged;
        @Nullable
        private MoltaFluidHandler txExit;

        private record ValveSnapshot(@Nullable SteamSegment segment, @Nullable SteamSegment.Snapshot segmentSnap,
                @Nullable MoltaFluidHandler exit, @Nullable Object exitSnap,
                int previousDepth, boolean previousPending) {
        }

        private ValveHandler(@Nullable Direction side) {
            this.side = side;
        }

        private void notifyChanged() {
            if (txDepth > 0) {
                pendingChanged = true;
            } else {
                setChanged();
            }
        }

        /** Pool delegation while open; legacy pass-through fallback off-server. */
        private SteamSegment pool() {
            if (!isOpen() || !onAxis(side)) {
                return null;
            }
            return ensurePoolSegment();
        }

        private MoltaFluidHandler through() {
            if (!isOpen() || !onAxis(side)) {
                return null;
            }
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            Direction entry = side != null ? side : facing;
            return exitHandler(entry);
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            SteamSegment segment = pool();
            if (segment != null) {
                return segment.getFluid();
            }
            MoltaFluidHandler exit = through();
            return exit != null ? exit.getFluidInTank(tank) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            SteamSegment segment = pool();
            if (segment != null) {
                return (int) Math.min(segment.maxAmountMb(), Integer.MAX_VALUE);
            }
            MoltaFluidHandler exit = through();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            SteamSegment segment = pool();
            if (segment != null) {
                if (stack.isEmpty()) {
                    return false;
                }
                MoltaFluidStack template = segment.getFluidTemplate();
                return template.isEmpty() || template.isFluidEqual(stack);
            }
            MoltaFluidHandler exit = through();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                int filled = segment.fill(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && filled > 0) {
                    notifyChanged();
                }
                return filled;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return 0;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.fill(capped, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(resource, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    notifyChanged();
                }
                return drained;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(MAX_FLOW_MB_PER_TICK, capped.getAmount()));
            return exit.drain(capped, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(maxDrain, action, MAX_FLOW_MB_PER_TICK);
                if (action.execute() && !drained.isEmpty()) {
                    notifyChanged();
                }
                return drained;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            return exit.drain(Math.min(MAX_FLOW_MB_PER_TICK, maxDrain), action);
        }

        @Override
        public Object captureSnapshot() {
            SteamSegment segment = pool();
            SteamSegment.Snapshot segSnap = segment != null ? segment.captureSnapshot() : null;
            MoltaFluidHandler exit = segment == null ? through() : null;
            Object exitSnap = exit != null ? exit.captureSnapshot() : null;
            txExit = exit;
            ValveSnapshot snap = new ValveSnapshot(segment, segSnap, exit, exitSnap, txDepth, pendingChanged);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof ValveSnapshot snap) {
                if (snap.segment() != null && snap.segmentSnap() != null) {
                    snap.segment().restoreSnapshot(snap.segmentSnap());
                }
                if (snap.exit() != null && snap.exitSnap() != null) {
                    snap.exit().restoreSnapshot(snap.exitSnap());
                }
                txDepth = Math.max(0, snap.previousDepth());
                pendingChanged = snap.previousPending();
                if (txDepth == 0) {
                    txExit = null;
                }
            }
        }

        @Override
        public void onFinalCommit() {
            boolean notify = txDepth > 0 && pendingChanged;
            MoltaFluidHandler exit = txExit;
            txDepth = 0;
            pendingChanged = false;
            txExit = null;
            if (exit != null) {
                exit.onFinalCommit();
            }
            if (notify) {
                setChanged();
            }
        }
    }
}
