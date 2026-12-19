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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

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
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    // Separate caches: exit lookups and neighbour lookups key directions
    // differently, sharing one map (or one key space) routes fills back upstream.
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> exitCaches =
            new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> neighbourCaches =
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

    public IFluidHandler handler(@Nullable Direction side) {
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
    private IFluidHandler downstreamHandler() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction facing = facing();
        BlockCapabilityCache<IFluidHandler, Direction> cache = exitCaches.computeIfAbsent(facing,
                side -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(side), side.getOpposite()));
        return cache.getCapability();
    }

    /** Handler of the block behind the regulator (the entry side). */
    private IFluidHandler upstreamHandler() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction facing = facing();
        BlockCapabilityCache<IFluidHandler, Direction> cache = exitCaches.computeIfAbsent(
                facing.getOpposite(),
                side -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(side), side.getOpposite()));
        return cache.getCapability();
    }

    private IFluidHandler neighbourHandler(BlockPos pos, Direction side) {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Direction toward = Direction.getNearest(pos.getX() - worldPosition.getX(),
                pos.getY() - worldPosition.getY(), pos.getZ() - worldPosition.getZ());
        BlockCapabilityCache<IFluidHandler, Direction> cache = neighbourCaches.computeIfAbsent(toward,
                ignored -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel, pos, side));
        return cache.getCapability();
    }

    public static boolean isSteamFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        return fluid == ModFluids.STEAM.get() || fluid == ModFluids.SUPERHEATED_STEAM.get()
                || fluid.is(STEAM_TAG);
    }

    static boolean isSuperheatedFluid(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
    }

    static double barOf(IFluidHandler handler) {
        if (handler == null) {
            return 0.0;
        }
        double best = 0.0;
        for (int i = 0; i < handler.getTanks(); i++) {
            int capacity = handler.getTankCapacity(i);
            if (capacity <= 0) {
                continue;
            }
            FluidStack fluid = handler.getFluidInTank(i);
            if (!isSteamFluid(fluid)) {
                continue;
            }
            best = Math.max(best, SteamPressureLogic.computeBar(fluid.getAmount(), capacity,
                    isSuperheatedFluid(fluid), 0, 0.0));
        }
        return best;
    }

    /** Remaining mB the exit tank can take before its pressure would pass {@code cap}. */
    private int roomToCapMb(IFluidHandler exit, FluidStack resource, double cap) {
        int capacity = 0;
        boolean superheated = isSuperheatedFluid(resource);
        double best = 0.0;
        for (int i = 0; i < exit.getTanks(); i++) {
            int tankCapacity = exit.getTankCapacity(i);
            if (tankCapacity <= 0) {
                continue;
            }
            FluidStack fluid = exit.getFluidInTank(i);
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
        IFluidHandler downstream = neighbourHandler(worldPosition.relative(facing), facing.getOpposite());
        double bar = barOf(downstream);
        if (bar > 0.0) {
            return bar;
        }
        IFluidHandler upstream = neighbourHandler(worldPosition.relative(facing.getOpposite()), facing);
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
        FluidStack template = upstream.getFluidTemplate();
        if (template.isEmpty()) {
            return true;
        }
        FluidStack offer = template.copyWithAmount(amount);
        int accepted = downstream.fill(offer, IFluidHandler.FluidAction.SIMULATE, amount);
        if (accepted <= 0) {
            if (upstreamRated > 0 && downstream.isCompressibleSteam()
                    && downstream.fluidId().equals(upstream.fluidId())) {
                downstream.reportSupplyPressure(Math.min(upstreamRated, capMbar));
            }
            return true;
        }
        offer.setAmount(accepted);
        FluidStack drained = upstream.drain(offer, IFluidHandler.FluidAction.EXECUTE, accepted);
        if (drained.isEmpty()) {
            return true;
        }
        int moved = downstream.fill(drained, IFluidHandler.FluidAction.EXECUTE, drained.getAmount());
        if (moved < drained.getAmount()) {
            FluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - moved);
            upstream.fill(leftover, IFluidHandler.FluidAction.EXECUTE, leftover.getAmount());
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
        IFluidHandler upstream = neighbourHandler(worldPosition.relative(facing.getOpposite()), facing);
        IFluidHandler downstream = neighbourHandler(worldPosition.relative(facing),
                facing.getOpposite());
        if (upstream == null || downstream == null || remainingTickBudget <= 0) {
            return;
        }
        double cap = getTargetBar();
        if (cap > 0.0 && barOf(downstream) >= cap) {
            return;
        }
        FluidStack available = upstream.drain(remainingTickBudget, IFluidHandler.FluidAction.SIMULATE);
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
        FluidStack offer = available.copy();
        offer.setAmount(allowed);
        int accepted = downstream.fill(offer, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            return;
        }
        FluidStack drained = upstream.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return;
        }
        int moved = downstream.fill(drained, IFluidHandler.FluidAction.EXECUTE);
        if (moved < drained.getAmount()) {
            FluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - moved);
            upstream.fill(leftover, IFluidHandler.FluidAction.EXECUTE);
        }
        if (moved > 0) {
            remainingTickBudget -= moved;
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Detent", detentIndex);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        detentIndex = Math.max(0, Math.min(DETENTS.length - 1, tag.getInt("Detent")));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final class RegulatorHandler implements IFluidHandler {
        private final Direction side;

        private RegulatorHandler(@Nullable Direction side) {
            this.side = side;
        }

        /** Downstream handler for fills: only the back face (or unsided access) may push in. */
        private IFluidHandler fillExit() {
            if (side != null && side != facing().getOpposite()) {
                return null;
            }
            return downstreamHandler();
        }

        /** Upstream handler for drains: only the front face (or unsided access) may pull. */
        private IFluidHandler drainSource() {
            if (side != null && side != facing()) {
                return null;
            }
            return upstreamHandler();
        }

        /** Tank view for reads: back-side readers see downstream, everyone else upstream. */
        private IFluidHandler viewSource() {
            if (!onAxis(side)) {
                return null;
            }
            return side == facing().getOpposite() ? downstreamHandler() : upstreamHandler();
        }

        private int cappedFill(IFluidHandler exit, FluidStack resource, FluidAction action) {
            int limit = Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget);
            if (limit <= 0) {
                return 0;
            }
            FluidStack capped = resource.copy();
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
            IFluidHandler exit = viewSource();
            return exit != null ? exit.getTanks() : 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler exit = viewSource();
            return exit != null ? exit.getFluidInTank(tank) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler exit = viewSource();
            return exit != null ? exit.getTankCapacity(tank) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler exit = viewSource();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler exit = fillExit();
            if (exit == null || resource.isEmpty() || !isSteamFluid(resource)) {
                return 0;
            }
            return cappedFill(exit, resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler source = drainSource();
            if (source == null || remainingTickBudget <= 0) {
                return FluidStack.EMPTY;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget),
                    capped.getAmount()));
            FluidStack drained = source.drain(capped, action);
            if (!drained.isEmpty() && action == FluidAction.EXECUTE) {
                remainingTickBudget -= drained.getAmount();
            }
            return drained;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler source = drainSource();
            if (source == null || remainingTickBudget <= 0) {
                return FluidStack.EMPTY;
            }
            int limit = Math.min(Math.min(MAX_FLOW_MB_PER_TICK, remainingTickBudget), maxDrain);
            if (limit <= 0) {
                return FluidStack.EMPTY;
            }
            FluidStack drained = source.drain(limit, action);
            if (!drained.isEmpty() && action == FluidAction.EXECUTE) {
                remainingTickBudget -= drained.getAmount();
            }
            return drained;
        }
    }
}
