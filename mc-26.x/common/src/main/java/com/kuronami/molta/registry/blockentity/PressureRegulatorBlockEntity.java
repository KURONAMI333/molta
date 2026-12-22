package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.logic.SteamPressureNetworkLogic;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.block.PressureRegulatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

import com.kuronami.molta.transfer.BlockFluidCache;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
/**
 * Pressure regulator body: steam enters the back face and leaves the front
 * face, at most 800 mB/t. A detent cap in BAR holds the downstream pressure
 * at or below the set value (detent {@code 0.0} is open). Machines beside
 * the front face read the cap through {@code getTargetBar()}.
 */
public class PressureRegulatorBlockEntity extends BlockEntity {
    public static final int MAX_FLOW_MB_PER_TICK = 800;
    /** Detent caps in BAR; the last entry (0.0) means open. */
    public static final double[] DETENTS = {2.0, 3.5, 6.0, 8.0, 0.0};
    private static final TagKey<Fluid> STEAM_TAG = TagKey.create(Registries.FLUID,
            Identifier.fromNamespaceAndPath("c", "steam"));

    // Separate caches: exit lookups and neighbour lookups key directions
    // differently, sharing one map (or one key space) routes fills back upstream.
    private final Map<Direction, BlockFluidCache> exitCaches =
            new EnumMap<>(Direction.class);
    private final Map<Direction, BlockFluidCache> neighbourCaches =
            new EnumMap<>(Direction.class);
    /** Shared per-tick transfer budget reset at the head of {@link #serverTick()}. */
    private int remainingTickBudget = MAX_FLOW_MB_PER_TICK;
    private int detentIndex = 1;

    public PressureRegulatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRESSURE_REGULATOR.get(), pos, state);
    }

    public int getDetentIndex() {
        return detentIndex;
    }

    public double getTargetBar() {
        return DETENTS[Math.max(0, Math.min(DETENTS.length - 1, detentIndex))];
    }

    public void setDetentIndex(int index) {
        detentIndex = Math.max(0, Math.min(DETENTS.length - 1, index));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Advances to the next detent and returns the new cap in BAR. */
    public double cycleDetent() {
        detentIndex = (detentIndex + 1) % DETENTS.length;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return getTargetBar();
    }

    public boolean isOpen() {
        return getTargetBar() <= 0.0;
    }

    public Direction facing() {
        return getBlockState().getValue(PressureRegulatorBlock.FACING);
    }

    public MoltaFluidHandler handler(@Nullable Direction side) {
        return new RegulatorHandler(side);
    }

    private boolean onAxis(@Nullable Direction side) {
        if (side == null) {
            return true;
        }
        Direction facing = facing();
        return side == facing || side == facing.getOpposite();
    }

    /** Handler of the block in front of the regulator (the exit side). */
    private MoltaFluidHandler downstreamHandler() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction facing = facing();
        BlockFluidCache cache = exitCaches.computeIfAbsent(facing,
                side -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(side), side.getOpposite()));
        return cache.getCapability();
    }

    /** Handler of the block behind the regulator (the entry side). */
    private MoltaFluidHandler upstreamHandler() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction facing = facing();
        BlockFluidCache cache = exitCaches.computeIfAbsent(
                facing.getOpposite(),
                side -> MoltaTransfer.get().createFluidCache( serverLevel,
                        worldPosition.relative(side), side.getOpposite()));
        return cache.getCapability();
    }

    private MoltaFluidHandler neighbourHandler(BlockPos pos, Direction side) {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction toward = Direction.getNearest(pos.getX() - worldPosition.getX(),
                pos.getY() - worldPosition.getY(), pos.getZ() - worldPosition.getZ(), Direction.NORTH);
        BlockFluidCache cache = neighbourCaches.computeIfAbsent(toward,
                ignored -> MoltaTransfer.get().createFluidCache( serverLevel, pos, side));
        return cache.getCapability();
    }

    public static boolean isSteamFluid(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || stack.is(STEAM_TAG);
    }

    static boolean isSuperheatedFluid(MoltaFluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    static double barOf(MoltaFluidHandler handler) {
        if (handler == null) {
            return 0.0;
        }
        double best = 0.0;
        for (int i = 0; i < handler.getTanks(); i++) {
            int capacity = handler.getTankCapacity(i);
            if (capacity <= 0) {
                continue;
            }
            MoltaFluidStack fluid = handler.getFluidInTank(i);
            if (!isSteamFluid(fluid)) {
                continue;
            }
            best = Math.max(best, SteamPressureLogic.computeBar(fluid.getAmount(), capacity,
                    isSuperheatedFluid(fluid), 0, 0.0));
        }
        return best;
    }

    /** Remaining mB the exit tank can take before its pressure would pass {@code cap}. */
    private int roomToCapMb(MoltaFluidHandler exit, MoltaFluidStack resource, double cap) {
        int capacity = 0;
        boolean superheated = isSuperheatedFluid(resource);
        double best = 0.0;
        for (int i = 0; i < exit.getTanks(); i++) {
            int tankCapacity = exit.getTankCapacity(i);
            if (tankCapacity <= 0) {
                continue;
            }
            MoltaFluidStack fluid = exit.getFluidInTank(i);
            if (!fluid.isEmpty() && !isSteamFluid(fluid)) {
                continue;
            }
            double bar = SteamPressureLogic.computeBar(fluid.getAmount(), tankCapacity,
                    isSuperheatedFluid(fluid), 0, 0.0);
            if (bar >= best) {
                best = bar;
                capacity = tankCapacity;
            }
        }
        if (capacity <= 0) {
            return MAX_FLOW_MB_PER_TICK;
        }
        double baseMax = superheated ? 10.0 : 6.0;
        double roomRatio = Math.max(0.0, (cap - best) / baseMax);
        int room = (int) Math.floor(roomRatio * capacity);
        return Math.max(0, Math.min(MAX_FLOW_MB_PER_TICK, room));
    }

    /** Downstream pressure in BAR when readable, otherwise the upstream pressure. */
    public double getCurrentBar() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return 0.0;
        }
        Direction facing = facing();
        SteamSegment downstreamSegment = SteamNetworkManager.get(serverLevel)
                .segmentAtOrAdjacent(serverLevel, worldPosition.relative(facing));
        if (downstreamSegment != null) {
            return downstreamSegment.pressureBar();
        }
        MoltaFluidHandler downstream = neighbourHandler(worldPosition.relative(facing), facing.getOpposite());
        double bar = barOf(downstream);
        if (bar > 0.0) {
            return bar;
        }
        MoltaFluidHandler upstream = neighbourHandler(worldPosition.relative(facing.getOpposite()), facing);
        return barOf(upstream);
    }

    /**
     * Exact pool-to-pool transfer when both faces touch segments: the
     * downstream pool is held at the detent pressure (the open detent targets
     * the network ceiling of 8.2 BAR normal / 10.5 BAR superheated). Returns
     * true when the pool path owns this tick, so the legacy handler path never
     * overfills a downstream segment.
     */
    private boolean tickPoolTransfer(ServerLevel serverLevel, Direction facing) {
        SteamNetworkManager manager = SteamNetworkManager.get(serverLevel);
        SteamSegment upstream = manager.segmentAtOrAdjacent(serverLevel,
                worldPosition.relative(facing.getOpposite()));
        SteamSegment downstream = manager.segmentAtOrAdjacent(serverLevel,
                worldPosition.relative(facing));
        if (upstream == null || downstream == null || upstream == downstream) {
            return false;
        }
        double cap = getTargetBar();
        boolean superheated = upstream.isSuperheated() || downstream.isSuperheated();
        int openCapMbar = superheated
                ? SteamPressureNetworkLogic.REGULATOR_OPEN_SUPER_MBAR
                : SteamPressureNetworkLogic.REGULATOR_OPEN_NORMAL_MBAR;
        int capMbar = cap > 0.0
                ? Math.min((int) Math.round(cap * 1000.0), openCapMbar)
                : openCapMbar;
        int amount = SteamPressureNetworkLogic.computeRegulatorTransferMb(
                upstream.toPoolState(), downstream.toPoolState(), capMbar, MAX_FLOW_MB_PER_TICK);
        int upstreamRated = upstream.supplyRatedMbar();
        if (amount <= 0) {
            if (upstreamRated > 0 && upstream.amountMb() > 0 && downstream.isCompressibleSteam()
                    && downstream.fluidId().equals(upstream.fluidId())) {
                downstream.reportSupplyPressure(Math.min(upstreamRated, capMbar));
            }
            return true;
        }
        MoltaFluidStack template = upstream.getFluidTemplate();
        if (template.isEmpty()) {
            return true;
        }
        MoltaFluidStack offer = template.copyWithAmount(amount);
        int accepted = downstream.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE, amount);
        if (accepted <= 0) {
            if (upstreamRated > 0 && downstream.isCompressibleSteam()
                    && downstream.fluidId().equals(upstream.fluidId())) {
                downstream.reportSupplyPressure(Math.min(upstreamRated, capMbar));
            }
            return true;
        }
        offer.setAmount(accepted);
        MoltaFluidStack drained = upstream.drain(offer, MoltaFluidHandler.FluidAction.EXECUTE, accepted);
        if (drained.isEmpty()) {
            return true;
        }
        int moved = downstream.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE, drained.getAmount());
        if (moved < drained.getAmount()) {
            MoltaFluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - moved);
            upstream.fill(leftover, MoltaFluidHandler.FluidAction.EXECUTE, leftover.getAmount());
        }
        if (moved > 0) {
            remainingTickBudget -= moved;
            setChanged();
            upstream.recordDemandFlow(moved);
            downstream.recordSupplyFlow(moved);
            if (upstreamRated > 0) {
                downstream.reportSupplyPressure(Math.min(upstreamRated, capMbar));
            }
        }
        return true;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        remainingTickBudget = MAX_FLOW_MB_PER_TICK;
        Direction facing = facing();
        if (tickPoolTransfer(serverLevel, facing)) {
            return;
        }
        MoltaFluidHandler upstream = neighbourHandler(worldPosition.relative(facing.getOpposite()), facing);
        MoltaFluidHandler downstream = neighbourHandler(worldPosition.relative(facing),
                facing.getOpposite());
        if (upstream == null || downstream == null || remainingTickBudget <= 0) {
            return;
        }
        double cap = getTargetBar();
        if (cap > 0.0 && barOf(downstream) >= cap) {
            return;
        }
        MoltaFluidStack available = upstream.drain(remainingTickBudget, MoltaFluidHandler.FluidAction.SIMULATE);
        if (available.isEmpty() || !isSteamFluid(available)) {
            return;
        }
        int allowed = Math.min(available.getAmount(), remainingTickBudget);
        if (cap > 0.0) {
            allowed = Math.min(allowed, roomToCapMb(downstream, available, cap));
        }
        if (allowed <= 0) {
            return;
        }
        MoltaFluidStack offer = available.copy();
        offer.setAmount(allowed);
        int accepted = downstream.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            return;
        }
        MoltaFluidStack drained = upstream.drain(accepted, MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return;
        }
        int moved = downstream.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE);
        if (moved < drained.getAmount()) {
            MoltaFluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - moved);
            upstream.fill(leftover, MoltaFluidHandler.FluidAction.EXECUTE);
        }
        if (moved > 0) {
            remainingTickBudget -= moved;
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Detent", detentIndex);
    }

    @Override
    protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        detentIndex = Math.max(0, Math.min(DETENTS.length - 1, tag.getIntOr("Detent", 0)));
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class RegulatorHandler implements MoltaFluidHandler {
        private final Direction side;
        @Nullable
        private MoltaFluidHandler txFillExit;
        @Nullable
        private MoltaFluidHandler txDrainSource;
        private int txDepth;

        private record RegulatorSnapshot(int budget,
                @Nullable MoltaFluidHandler fillExit, @Nullable Object fillSnap,
                @Nullable MoltaFluidHandler drainSource, @Nullable Object drainSnap,
                @Nullable MoltaFluidHandler previousFillExit, @Nullable MoltaFluidHandler previousDrainSource,
                int previousDepth) {
        }

        private RegulatorHandler(@Nullable Direction side) {
            this.side = side;
        }

        /** Downstream handler for fills: only the back face (or unsided access) may push in. */
        private MoltaFluidHandler fillExit() {
            if (side != null && side != facing().getOpposite()) {
                return null;
            }
            return downstreamHandler();
        }

        /** Upstream handler for drains: only the front face (or unsided access) may pull. */
        private MoltaFluidHandler drainSource() {
            if (side != null && side != facing()) {
                return null;
            }
            return upstreamHandler();
        }

        /** Tank view for reads: back-side readers see downstream, everyone else upstream. */
        private MoltaFluidHandler viewSource() {
            if (!onAxis(side)) {
                return null;
            }
            return side == facing().getOpposite() ? downstreamHandler() : upstreamHandler();
        }

        private int cappedFill(MoltaFluidHandler exit, MoltaFluidStack resource, FluidAction action) {
            int limit = Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget);
            if (limit <= 0) {
                return 0;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(limit, capped.getAmount()));
            double cap = getTargetBar();
            if (cap > 0.0) {
                if (barOf(exit) >= cap) {
                    return 0;
                }
                int room = roomToCapMb(exit, resource, cap);
                if (room <= 0) {
                    return 0;
                }
                capped.setAmount(Math.min(capped.getAmount(), room));
                if (level instanceof ServerLevel serverLevel) {
                    SteamSegment downstreamSegment = SteamNetworkManager.get(serverLevel)
                            .segmentAtOrAdjacent(serverLevel, worldPosition.relative(facing()));
                    if (downstreamSegment != null) {
                        int capMbar = (int) Math.round(cap * 1000.0);
                        long target = SteamPressureNetworkLogic.targetAmountMb(
                                downstreamSegment.ratedVolumeMb(), capMbar, isSuperheatedFluid(resource));
                        long roomSeg = Math.max(0L, target - downstreamSegment.amountMb());
                        if (roomSeg <= 0) {
                            return 0;
                        }
                        capped.setAmount((int) Math.min(capped.getAmount(),
                                Math.min(roomSeg, Integer.MAX_VALUE)));
                    }
                }
            }
            int moved = exit.fill(capped, action);
            if (moved > 0 && action == FluidAction.EXECUTE) {
                remainingTickBudget -= moved;
            }
            return moved;
        }

        @Override
        public int getTanks() {
            MoltaFluidHandler exit = viewSource();
            return exit != null ? exit.getTanks() : 1;
        }

        @Override
        public MoltaFluidStack getFluidInTank(int tank) {
            MoltaFluidHandler exit = viewSource();
            return exit != null ? exit.getFluidInTank(tank) : MoltaFluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            MoltaFluidHandler exit = viewSource();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, MoltaFluidStack stack) {
            MoltaFluidHandler exit = viewSource();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidHandler exit = fillExit();
            if (exit == null || resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return cappedFill(exit, resource, action);
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            MoltaFluidHandler source = drainSource();
            if (source == null || remainingTickBudget <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget),
                    capped.getAmount()));
            MoltaFluidStack drained = source.drain(capped, action);
            if (!drained.isEmpty() && action == FluidAction.EXECUTE) {
                remainingTickBudget -= drained.getAmount();
            }
            return drained;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            MoltaFluidHandler source = drainSource();
            if (source == null || remainingTickBudget <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            int limit = Math.min(Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget), maxDrain);
            if (limit <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack drained = source.drain(limit, action);
            if (!drained.isEmpty() && action == FluidAction.EXECUTE) {
                remainingTickBudget -= drained.getAmount();
            }
            return drained;
        }

        @Override
        public Object captureSnapshot() {
            MoltaFluidHandler exit = fillExit();
            MoltaFluidHandler source = drainSource();
            Object exitSnap = exit != null ? exit.captureSnapshot() : null;
            Object sourceSnap = (source != null && source != exit) ? source.captureSnapshot() : null;
            MoltaFluidHandler prevExit = txFillExit;
            MoltaFluidHandler prevSource = txDrainSource;
            txFillExit = exit;
            txDrainSource = source != exit ? source : null;
            RegulatorSnapshot snap = new RegulatorSnapshot(remainingTickBudget, exit, exitSnap,
                    source != exit ? source : null, sourceSnap, prevExit, prevSource, txDepth);
            txDepth++;
            return snap;
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            if (snapshot instanceof RegulatorSnapshot snap) {
                remainingTickBudget = snap.budget();
                if (snap.fillExit() != null && snap.fillSnap() != null) {
                    snap.fillExit().restoreSnapshot(snap.fillSnap());
                }
                if (snap.drainSource() != null && snap.drainSnap() != null) {
                    snap.drainSource().restoreSnapshot(snap.drainSnap());
                }
                txDepth = Math.max(0, snap.previousDepth());
                if (txDepth == 0) {
                    txFillExit = null;
                    txDrainSource = null;
                } else {
                    txFillExit = snap.previousFillExit();
                    txDrainSource = snap.previousDrainSource();
                }
            }
        }

        @Override
        public void onFinalCommit() {
            MoltaFluidHandler exit = txFillExit;
            MoltaFluidHandler source = txDrainSource;
            txDepth = 0;
            txFillExit = null;
            txDrainSource = null;
            if (exit != null) {
                exit.onFinalCommit();
            }
            if (source != null) {
                source.onFinalCommit();
            }
        }
    }
}
