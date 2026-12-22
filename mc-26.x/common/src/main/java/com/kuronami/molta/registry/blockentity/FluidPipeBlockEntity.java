package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.logic.MoltenTroughLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidTank;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueOutput;
import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
/**
 * One fluid pipe segment: 1,000 mB of rated volume in the connected
 * {@link SteamSegment} pool — the pool, not this block entity, is the
 * single source of truth. The local {@link FluidTank} is only a client
 * mirror of this pipe share. EXTRACT faces pull external handlers into
 * the pool; NORMAL faces push pool fluid to external handlers (machines,
 * tanks, boilers). Member-to-member transfer never happens: linked
 * pipes already share one pool. Steam compresses to 1.5x rated volume.
 */
public class FluidPipeBlockEntity extends BlockEntity implements IPipeBlockedFaces, ISteamPoolMember {
    private int blockedMask;
    public static final int CAPACITY_MB = 1000;
    public static final int MAX_FLOW_MB_PER_TICK = 200;

    protected final int maxFlowMbPerTick;
    private final MoltaFluidTank tank;
    private MoltaFluidStack savedPoolShare = MoltaFluidStack.EMPTY;
    private final Map<Direction, BlockFluidCache> caches =
            new EnumMap<>(Direction.class);
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private long lastSyncTick = -100L;
    private MoltaFluidStack visualFlowFluid = MoltaFluidStack.EMPTY;
    private int visualFlowTicks = 0;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.FLUID_PIPE.get(), pos, state, MAX_FLOW_MB_PER_TICK);
    }

    protected FluidPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int maxFlowMbPerTick) {
        super(type, pos, state);
        this.maxFlowMbPerTick = maxFlowMbPerTick;
        this.tank = new MoltaFluidTank(CAPACITY_MB, stack -> {
            MoltaFluidStack current = currentFluid();
            return (current.isEmpty() || current.isFluidEqual(stack)) && canCarry(stack);
        });
    }

    /**
     * Cast-iron and bronze pipes soften under molten-metal heat; only the
     * cinder-gold pipe is rated for it. Steam stays far below the limit.
     */
    protected boolean acceptsHotFluids() {
        return false;
    }

    /** True for molten metal, lava and anything else at trough heat. */
    public static boolean isHotFluid(MoltaFluidStack stack) {
        return stack != null && !stack.isEmpty()
                && MoltaTransfer.get().getFluidTemperature(stack) >= MoltenTroughLogic.MIN_HOT_TEMPERATURE;
    }

    /** Whether this pipe may carry {@code stack}: same-fluid rule plus the heat rating. */
    public boolean canCarry(MoltaFluidStack stack) {
        return acceptsHotFluids() || !isHotFluid(stack);
    }

    private MoltaFluidStack currentFluid() {
        return tank == null ? MoltaFluidStack.EMPTY : tank.getFluid();
    }

    /** Legacy mirror of this pipe pool share (synced from the segment on the server). */
    public MoltaFluidTank getTank() {
        syncMirrorFromPool();
        return tank;
    }

    public int getFluidAmount() {
        SteamSegment segment = ensurePoolSegment();
        if (segment != null) {
            return segment.shareFor(worldPosition).getAmount();
        }
        return tank.getFluidAmount();
    }

    /**
     * Fluid locked into this pipe's pool right now, empty while the pool is
     * empty. Neighbours consult this before pushing into the pipe so an empty
     * line is never claimed by the wrong fluid (exhaust into steam, water
     * into exhaust).
     */
    public MoltaFluidStack getPoolFluid() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            return segment.getFluidTemplate();
        }
        return savedPoolShare == null ? MoltaFluidStack.EMPTY : savedPoolShare.copy();
    }

    /** Fluid shown inside the transparent glass pipe (pool share or actively streaming). */
    public MoltaFluidStack getRenderFluid() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            MoltaFluidStack share = segment.shareFor(worldPosition);
            if (!share.isEmpty()) {
                return share;
            }
        } else if (!tank.isEmpty()) {
            return tank.getFluid();
        }
        return visualFlowFluid;
    }

    private void recordVisualFlow(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        int amount = Math.max(300, Math.min(CAPACITY_MB, stack.getAmount()));
        this.visualFlowFluid = stack.copyWithAmount(amount);
        this.visualFlowTicks = 12;
    }

    public PipeConnection connection(Direction dir) {
        return getBlockState().getValue(AbstractPipeBlock.property(dir));
    }

    @Override
    public boolean isFaceBlocked(Direction dir) {
        return (blockedMask & (1 << dir.ordinal())) != 0;
    }

    @Override
    public void setFaceBlocked(Direction dir, boolean blocked) {
        int bit = 1 << dir.ordinal();
        int next = blocked ? (blockedMask | bit) : (blockedMask & ~bit);
        if (next != blockedMask) {
            blockedMask = next;
            setChanged();
        }
    }

    // ------------------------------------------------------------------
    // Pool membership
    // ------------------------------------------------------------------

    @Override
    public int getPoolRatedVolumeMb() {
        return CAPACITY_MB;
    }

    @Override
    public boolean canConnectPool(Direction side) {
        return side != null && connection(side) != PipeConnection.NONE && !isFaceBlocked(side);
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
        if (displayFluid == null || displayFluid.isEmpty() || shareAmountMb <= 0) {
            tank.setFluid(MoltaFluidStack.EMPTY);
            return;
        }
        tank.setFluid(displayFluid.copyWithAmount(shareAmountMb));
        recordVisualFlow(displayFluid.copyWithAmount(shareAmountMb));
    }

    private SteamNetworkManager poolManager() {
        return level instanceof ServerLevel serverLevel ? SteamNetworkManager.get(serverLevel) : null;
    }

    @Nullable
    private SteamSegment poolSegment() {
        SteamNetworkManager manager = poolManager();
        return manager == null ? null
                : manager.getSegment((ServerLevel) level, worldPosition);
    }

    @Nullable
    private SteamSegment ensurePoolSegment() {
        SteamNetworkManager manager = poolManager();
        return manager == null ? null
                : manager.getOrCreateSegment((ServerLevel) level, worldPosition);
    }

    @Override
    public void syncMirrorFromPool() {
        SteamSegment segment = poolSegment();
        if (segment == null) {
            return;
        }
        MoltaFluidStack share = segment.shareFor(worldPosition);
        if (!MoltaFluidStack.isSameFluidSameComponents(share, tank.getFluid())
                || share.getAmount() != tank.getFluidAmount()) {
            tank.setFluid(share);
            setChanged();
        }
    }

    /** This pipe share right now; on the server always recomputed from the pool. */
    private MoltaFluidStack currentPoolShare() {
        SteamSegment segment = poolSegment();
        if (segment != null) {
            MoltaFluidStack share = segment.shareFor(worldPosition);
            savedPoolShare = share.isEmpty() ? MoltaFluidStack.EMPTY : share.copy();
            return share;
        }
        return savedPoolShare;
    }

    // NeoForge IBlockEntityExtension hook (Fabric invokes via ServerBlockEntityEvents).
    public void onLoad() {
        if (level instanceof ServerLevel serverLevel) {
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
            boolean stillPipeHere = serverLevel.isLoaded(worldPosition)
                    && serverLevel.getBlockState(worldPosition).getBlock() == getBlockState().getBlock();
            if (stillPipeHere) {
                // Chunk unload (or same-block replacement): volume and
                // share leave together into the saved share, no split.
                manager.onMemberUnloaded(serverLevel, worldPosition, this);
            } else {
                // Block destroyed: remaining members split, share discarded.
                manager.onMemberRemoved(serverLevel, worldPosition, this);
            }
        }
        super.setRemoved();
    }

    // ------------------------------------------------------------------
    // External handler access (pool delegation)
    // ------------------------------------------------------------------

    /** External handler as seen from {@code side} (null = no specific face). */
    public MoltaFluidHandler handler(@Nullable Direction side) {
        return new PipeHandler(side);
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        SteamSegment segment = ensurePoolSegment();
        if (segment == null) {
            return;
        }
        syncMirrorFromPool();
        MoltaFluidStack share = segment.shareFor(worldPosition);
        if (!share.isEmpty()) {
            recordVisualFlow(share);
        } else if (visualFlowTicks > 0) {
            visualFlowTicks--;
            if (visualFlowTicks == 0) {
                visualFlowFluid = MoltaFluidStack.EMPTY;
            }
        }
        int budget = maxFlowMbPerTick;

        // Pull in through EXTRACT faces: external handlers into the pool.
        for (Direction dir : Direction.values()) {
            if (budget <= 0 || segment.amountMb() >= segment.maxAmountMb()
                    || connection(dir) != PipeConnection.EXTRACT) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!serverLevel.isLoaded(neighborPos) || sameSegmentMember(serverLevel, neighborPos, segment)) {
                continue;
            }
            MoltaFluidHandler source = handler(dir, serverLevel);
            if (source == null) {
                continue;
            }
            MoltaFluidStack simulated = source.drain(budget, MoltaFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty() || !canCarry(simulated)) {
                continue;
            }
            int simAccepted = segment.fill(simulated, MoltaFluidHandler.FluidAction.SIMULATE, budget);
            if (simAccepted <= 0) {
                continue;
            }
            MoltaFluidStack drained = source.drain(simAccepted, MoltaFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            int accepted = segment.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE, budget);
            budget -= accepted;
            if (accepted > 0) {
                if (SteamSegment.isSteamFluid(drained.getFluid())) {
                    segment.recordSupplyFlow(accepted);
                    if (!isBoilerSource(serverLevel, neighborPos)) {
                        segment.reportSupplyPressure(SteamPressureNetworkLogic.baseMbar(
                                SteamSegment.isSuperheatedFluid(drained.getFluid())));
                    }
                }
                recordVisualFlow(drained);
                setChanged();
            }
        }

        // Push out through NORMAL faces to non-members only. Members
        // share the pool already, so no bucket relay between pipes. The
        // share split mirrors the legacy per-pipe loop: the budget starts
        // at the pool amount (not the rate cap) and the exit count is
        // fixed, so a face that accepts nothing does not hand its share
        // to the next face — an upstream pipe fed by an intake therefore
        // never drains itself empty into a boiler backflow.
        int remaining = (int) Math.min(maxFlowMbPerTick, segment.amountMb());
        int exits = 0;
        for (Direction dir : Direction.values()) {
            if (connection(dir) != PipeConnection.NORMAL) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!serverLevel.isLoaded(neighborPos)
                    || sameSegmentMember(serverLevel, neighborPos, segment)) {
                continue;
            }
            exits++;
        }
        for (Direction dir : Direction.values()) {
            if (remaining <= 0 || segment.amountMb() <= 0 || exits <= 0
                    || connection(dir) != PipeConnection.NORMAL) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!serverLevel.isLoaded(neighborPos)
                    || sameSegmentMember(serverLevel, neighborPos, segment)) {
                continue;
            }
            MoltaFluidHandler dest = handler(dir, serverLevel);
            if (dest == null) {
                continue;
            }
            int sharePush = Math.max(1, remaining / exits);
            MoltaFluidStack offer = segment.getFluid();
            if (offer.isEmpty()) {
                break;
            }
            offer.setAmount((int) Math.min(sharePush, segment.amountMb()));
            int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            MoltaFluidStack toMove = offer.copy();
            toMove.setAmount(accepted);
            int moved = dest.fill(toMove, MoltaFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                segment.drain(moved, MoltaFluidHandler.FluidAction.EXECUTE, maxFlowMbPerTick);
                segment.recordDemandFlow(moved);
                recordVisualFlow(toMove.copyWithAmount(moved));
                remaining -= moved;
                setChanged();
            }
        }
        maybeSyncClient(serverLevel);
    }

    private boolean sameSegmentMember(ServerLevel serverLevel, BlockPos neighborPos, SteamSegment own) {
        if (!serverLevel.isLoaded(neighborPos)) {
            return false;
        }
        SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
        BlockPos probe = neighborPos;
        BlockState neighborState = serverLevel.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof MachinePartBlock) {
            probe = MachineFootprint.masterPos(neighborPos, neighborState);
            if (!serverLevel.isLoaded(probe)) {
                return false;
            }
        }
        BlockEntity neighbor = serverLevel.getBlockEntity(probe);
        if (!(neighbor instanceof ISteamPoolMember)) {
            return false;
        }
        return manager.getSegment(serverLevel, neighborPos) == own
                || manager.getSegment(serverLevel, probe) == own;
    }

    private static boolean isBoilerSource(ServerLevel serverLevel, BlockPos pos) {
        BlockPos probe = pos;
        BlockState state = serverLevel.getBlockState(pos);
        if (state.getBlock() instanceof MachinePartBlock) {
            probe = MachineFootprint.masterPos(pos, state);
            if (!serverLevel.isLoaded(probe)) {
                return false;
            }
        }
        BlockEntity be = serverLevel.getBlockEntity(probe);
        return be instanceof SteamBoilerBlockEntity
                || be instanceof MagmaBoilerBlockEntity
                || be instanceof HighPressureBoilerBlockEntity
                || be instanceof WasteHeatBoilerBlockEntity
                || be instanceof MagmaCoreBlockEntity;
    }

    /** Sends the rendered fluid to clients when it changes enough, at most every 4 ticks. */
    private void maybeSyncClient(ServerLevel serverLevel) {
        MoltaFluidStack fluid = getRenderFluid();
        Fluid current = fluid.isEmpty() ? null : fluid.getFluid();
        int amount = fluid.getAmount();
        boolean typeChanged = current != lastSyncedFluid;
        boolean emptyChanged = (amount <= 0) != (lastSyncedAmount <= 0);
        boolean amountChanged = Math.abs(amount - lastSyncedAmount) >= 50;
        if (!typeChanged && !emptyChanged && !amountChanged) {
            return;
        }
        long now = serverLevel.getGameTime();
        if (now - lastSyncTick < 4L) {
            return;
        }
        lastSyncedFluid = current;
        lastSyncedAmount = amount;
        lastSyncTick = now;
        BlockState state = getBlockState();
        serverLevel.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        TagValueOutput output = MoltaUpdateTags.createOutput(ProblemReporter.DISCARDING, provider);
        saveAdditional(output);
        if (tank.isEmpty() && !visualFlowFluid.isEmpty()) {
            output.store("VisualFluid", MoltaFluidStack.CODEC, visualFlowFluid);
        }
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private MoltaFluidHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockFluidCache cache = caches.computeIfAbsent(dir,
                d -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("BlockedMask", blockedMask);
        MoltaFluidStack share = currentPoolShare();
        syncMirrorFromPool();
        tank.save(output.child("Tank"));
        if (!share.isEmpty()) {
            output.store("PoolFluid", MoltaFluidStack.CODEC, share);
            output.putInt("PoolAmount", share.getAmount());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        blockedMask = input.getIntOr("BlockedMask", 0);
        if (input.child("Tank").isPresent()) {
            input.child("Tank").ifPresent(tank::load);
        } else {
            tank.setFluid(MoltaFluidStack.EMPTY);
        }
        if (input.child("PoolFluid").isPresent()) {
            MoltaFluidStack parsed = input.read("PoolFluid", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY);
            int amount = input.getIntOr("PoolAmount", parsed.getAmount());
            savedPoolShare = parsed.isEmpty() || amount <= 0
                    ? MoltaFluidStack.EMPTY : parsed.copyWithAmount(amount);
        } else if (!tank.isEmpty()) {
            // Pre-pool worlds: the legacy per-pipe tank becomes the saved share.
            savedPoolShare = tank.getFluid().copy();
        } else {
            savedPoolShare = MoltaFluidStack.EMPTY;
        }
        if (input.child("VisualFluid").isPresent()) {
            visualFlowFluid = input.read("VisualFluid", MoltaFluidStack.CODEC).orElse(MoltaFluidStack.EMPTY);
            visualFlowTicks = visualFlowFluid.isEmpty() ? 0 : 12;
        } else {
            visualFlowFluid = MoltaFluidStack.EMPTY;
            visualFlowTicks = 0;
        }
        MoltaFluidStack rendered = getRenderFluid();
        lastSyncedFluid = rendered.isEmpty() ? null : rendered.getFluid();
        lastSyncedAmount = rendered.getAmount();
        lastSyncTick = -100L;
    }
    /** Capability view from one face; delegates to the segment pool, capped per call. */
    private final class PipeHandler implements MoltaFluidHandler {
        private final Direction side;
        private int txDepth;
        private boolean pendingChanged;

        private record PipeSnapshot(@Nullable SteamSegment segment, @Nullable SteamSegment.Snapshot segmentSnap,
                Object tankSnap, MoltaFluidStack visualFluid, int visualTicks,
                int previousDepth, boolean previousPending) {
        }

        private PipeHandler(@Nullable Direction side) {
            this.side = side;
        }

        private void notifyChanged() {
            if (txDepth > 0) {
                pendingChanged = true;
            } else {
                setChanged();
            }
        }

        private boolean faceAllowsFill() {
            return side == null || connection(side) == PipeConnection.NORMAL;
        }

        private boolean faceAllowsDrain() {
            return side == null || connection(side) == PipeConnection.NORMAL;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tankIndex) {
            SteamSegment segment = ensurePoolSegment();
            return segment != null ? segment.getFluid() : tank.getFluidInTank(tankIndex);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            SteamSegment segment = poolSegment();
            if (segment != null) {
                return (int) Math.min(segment.maxAmountMb(), Integer.MAX_VALUE);
            }
            return tank.getTankCapacity(tankIndex);
        }

        @Override
        public boolean isFluidValid(int tankIndex, MoltaFluidStack stack) {
            if (!canCarry(stack)) {
                return false;
            }
            SteamSegment segment = poolSegment();
            if (segment != null) {
                if (stack.isEmpty()) {
                    return false;
                }
                MoltaFluidStack template = segment.getFluidTemplate();
                return template.isEmpty() || template.isFluidEqual(stack);
            }
            return tank.isFluidValid(tankIndex, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            if (!faceAllowsFill() || !canCarry(resource)) {
                return 0;
            }
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                int filled = segment.fill(resource, action, maxFlowMbPerTick);
                if (action.execute() && filled > 0) {
                    recordVisualFlow(resource.copyWithAmount(filled));
                    notifyChanged();
                }
                return filled;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(maxFlowMbPerTick, capped.getAmount()));
            int filled = tank.fill(capped, action);
            if (action.execute() && filled > 0) {
                recordVisualFlow(capped);
            }
            return filled;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            if (!faceAllowsDrain()) {
                return MoltaFluidStack.EMPTY;
            }
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(resource, action, maxFlowMbPerTick);
                if (action.execute() && !drained.isEmpty()) {
                    segment.recordDemandFlow(drained.getAmount());
                    notifyChanged();
                }
                return drained;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(maxFlowMbPerTick, capped.getAmount()));
            return tank.drain(capped, action);
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            if (!faceAllowsDrain()) {
                return MoltaFluidStack.EMPTY;
            }
            SteamSegment segment = ensurePoolSegment();
            if (segment != null) {
                MoltaFluidStack drained = segment.drain(maxDrain, action, maxFlowMbPerTick);
                if (action.execute() && !drained.isEmpty()) {
                    segment.recordDemandFlow(drained.getAmount());
                    notifyChanged();
                }
                return drained;
            }
            return tank.drain(Math.min(maxFlowMbPerTick, maxDrain), action);
        }

        @Override
        public Object captureSnapshot() {
            SteamSegment segment = ensurePoolSegment();
            SteamSegment.Snapshot segSnap = segment != null ? segment.captureSnapshot() : null;
            Object tankSnap = tank.captureSnapshot();
            PipeSnapshot snap = new PipeSnapshot(segment, segSnap, tankSnap,
                    visualFlowFluid.copy(), visualFlowTicks, txDepth, pendingChanged);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof PipeSnapshot snap) {
                if (snap.segment() != null && snap.segmentSnap() != null) {
                    snap.segment().restoreSnapshot(snap.segmentSnap());
                }
                tank.restoreSnapshot(snap.tankSnap());
                visualFlowFluid = snap.visualFluid().isEmpty() ? MoltaFluidStack.EMPTY : snap.visualFluid().copy();
                visualFlowTicks = snap.visualTicks();
                txDepth = Math.max(0, snap.previousDepth());
                pendingChanged = snap.previousPending();
            }
        }

        @Override
        public void onFinalCommit() {
            boolean notify = txDepth > 0 && pendingChanged;
            txDepth = 0;
            pendingChanged = false;
            tank.onFinalCommit();
            if (notify) {
                setChanged();
            }
        }
    }
}
