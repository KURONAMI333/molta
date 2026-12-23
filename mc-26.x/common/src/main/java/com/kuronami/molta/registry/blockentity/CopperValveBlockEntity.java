package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.logic.ValveOpeningLogic;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.network.steam.ISteamPoolMember;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CopperValveBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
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
    private int lastFlowDirOrdinal = -1;
    private int flowDecayTicks = 0;
    private boolean reverseBlocked = false;
    private int remainingTickBudget;

    public CopperValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_VALVE.get(), pos, state);
    }

    public boolean isOpen() {
        return getBlockState().getValue(CopperValveBlock.OPEN);
    }

    public int getEffectiveStage() {
        return ValveOpeningLogic.effectiveStage(isOpen(), getBlockState().getValue(CopperValveBlock.STAGE));
    }

    public boolean isOneWay() {
        return getBlockState().getValue(CopperValveBlock.ONE_WAY);
    }

    public boolean isPowered() {
        return powered;
    }

    public boolean isPoolMember() {
        return ValveOpeningLogic.isPoolMember(isOpen(), getBlockState().getValue(CopperValveBlock.STAGE),
                isOneWay());
    }

    /** Last direction fluid moved through a throttled / one-way valve, or -1 within 12 ticks of no flow. */
    public int getLastFlowDirOrdinal() {
        return lastFlowDirOrdinal;
    }

    /** True while a one-way valve is blocking a reverse pressure (steam) or fill-ratio (liquid) gradient. */
    public boolean isReverseBlocked() {
        return reverseBlocked;
    }

    /** Redstone edge: powered closes (STAGE kept), unpowered restores the stage if above zero. */
    public void onRedstoneChanged(boolean nowPowered) {
        if (nowPowered == powered) {
            return;
        }
        powered = nowPowered;
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = getBlockState();
        boolean change;
        if (nowPowered) {
            change = state.getValue(CopperValveBlock.OPEN);
        } else {
            change = !state.getValue(CopperValveBlock.OPEN) && state.getValue(CopperValveBlock.STAGE) > 0;
        }
        if (change) {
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
        return isPoolMember() && onAxis(side);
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
        if (level instanceof ServerLevel serverLevel && isPoolMember()) {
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
        return level instanceof ServerLevel serverLevel && isPoolMember()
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

    // ------------------------------------------------------------------
    // Boundary ticker (throttled stages 1..3 and one-way at any stage)
    // ------------------------------------------------------------------

    private record TankView(int tank, MoltaFluidStack fluid, int capacity) {
    }

    public void serverTick() {
        remainingTickBudget = ValveOpeningLogic.rateCapMbPerTick(getEffectiveStage(), MAX_FLOW_MB_PER_TICK);
        if (flowDecayTicks > 0) {
            flowDecayTicks--;
            if (flowDecayTicks == 0) {
                lastFlowDirOrdinal = -1;
            }
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (isPoolMember() || getEffectiveStage() <= 0) {
            reverseBlocked = false;
            return;
        }
        tickPoolTransfer(serverLevel, getBlockState().getValue(CopperValveBlock.FACING));
    }

    /**
     * Segment sitting exactly in {@code cell}: never scans neighbouring cells,
     * so a closed valve / wall / air gap is a hard boundary and can never pair
     * the valve with an unrelated pipe network touching the gap sideways.
     * A machine part cell resolves to its controller cell.
     */
    @Nullable
    public static SteamSegment exactSegment(ServerLevel level, BlockPos cell) {
        if (!level.isLoaded(cell)) {
            return null;
        }
        BlockPos probe = cell;
        BlockState state = level.getBlockState(cell);
        if (state.getBlock() instanceof MachinePartBlock) {
            probe = MachineFootprint.masterPos(cell, state);
            if (!level.isLoaded(probe)) {
                return null;
            }
        }
        return SteamNetworkManager.get(level).getSegment(level, probe);
    }

    private boolean hasBothSideSegments(ServerLevel serverLevel, Direction facing) {
        SteamSegment upstream = exactSegment(serverLevel, worldPosition.relative(facing.getOpposite()));
        SteamSegment downstream = exactSegment(serverLevel, worldPosition.relative(facing));
        return upstream != null && downstream != null && upstream != downstream;
    }

    private void tickPoolTransfer(ServerLevel serverLevel, Direction facing) {
        SteamSegment upstream = exactSegment(serverLevel, worldPosition.relative(facing.getOpposite()));
        SteamSegment downstream = exactSegment(serverLevel, worldPosition.relative(facing));
        if (upstream != null && downstream != null && upstream != downstream) {
            tickSegmentTransfer(upstream, downstream, facing);
            return;
        }
        tickHandlerTransfer(facing);
    }

    private void tickSegmentTransfer(SteamSegment upstream, SteamSegment downstream, Direction facing) {
        boolean oneWay = isOneWay();
        int stage = getEffectiveStage();
        MoltaFluidStack upTemplate = upstream.getFluidTemplate();
        MoltaFluidStack downTemplate = downstream.getFluidTemplate();
        if (!upTemplate.isEmpty() && !downTemplate.isEmpty()
                && !upTemplate.isFluidEqual(downTemplate)) {
            reverseBlocked = false;
            return;
        }
        int upAmount = clampInt(upstream.amountMb());
        int downAmount = clampInt(downstream.amountMb());
        int upRated = clampInt(upstream.ratedVolumeMb());
        int downRated = clampInt(downstream.ratedVolumeMb());
        boolean steam = upstream.isCompressibleSteam() || downstream.isCompressibleSteam();
        int upMbar = 0;
        int downMbar = 0;
        int amount;
        if (steam) {
            // Compare actual stored densities so a propagated supply rating
            // does not cancel the gradient, and equilibrium stops the flow.
            upMbar = upstream.storedPressureMbar();
            downMbar = downstream.storedPressureMbar();
            amount = ValveOpeningLogic.computeSteamTransferMb(upAmount, upRated, upMbar,
                    downAmount, downRated, downMbar, stage, oneWay, MAX_FLOW_MB_PER_TICK);
        } else {
            amount = ValveOpeningLogic.computeLiquidTransferMb(upAmount, upRated,
                    downAmount, downRated, stage, oneWay, MAX_FLOW_MB_PER_TICK);
        }
        if (amount > remainingTickBudget) {
            amount = remainingTickBudget;
        } else if (amount < -remainingTickBudget) {
            amount = -remainingTickBudget;
        }
        int moved = 0;
        if (amount > 0) {
            moved = transferSegment(upstream, downstream, amount);
        } else if (amount < 0) {
            moved = -transferSegment(downstream, upstream, -amount);
        }
        if (moved > 0) {
            remainingTickBudget = Math.max(0, remainingTickBudget - moved);
            recordFlow(facing.ordinal());
            upstream.recordDemandFlow(moved);
            upstream.recordDemandPos(worldPosition.relative(facing.getOpposite()));
            downstream.recordSupplyFlow(moved);
            downstream.recordSupplyPos(worldPosition.relative(facing));
            setChanged();
        } else if (moved < 0) {
            remainingTickBudget = Math.max(0, remainingTickBudget + moved);
            recordFlow(facing.getOpposite().ordinal());
            downstream.recordDemandFlow(-moved);
            downstream.recordDemandPos(worldPosition.relative(facing));
            upstream.recordSupplyFlow(-moved);
            upstream.recordSupplyPos(worldPosition.relative(facing.getOpposite()));
            setChanged();
        }
        int upSupplyRated = upstream.supplyRatedMbar();
        int downSupplyRated = downstream.supplyRatedMbar();
        if (oneWay) {
            if (upSupplyRated > 0 && upstream.amountMb() > 0 && downstream.isCompressibleSteam()
                    && downstream.fluidId().equals(upstream.fluidId())) {
                downstream.reportSupplyPressure(upSupplyRated);
            }
        } else {
            if (upSupplyRated > downSupplyRated && upstream.amountMb() > 0
                    && downstream.isCompressibleSteam()
                    && downstream.fluidId().equals(upstream.fluidId())) {
                downstream.reportSupplyPressure(upSupplyRated);
            } else if (downSupplyRated > upSupplyRated && downstream.amountMb() > 0
                    && upstream.isCompressibleSteam()
                    && upstream.fluidId().equals(downstream.fluidId())) {
                upstream.reportSupplyPressure(downSupplyRated);
            }
        }
        reverseBlocked = isReverseBlocked(oneWay, steam, moved, flowDecayTicks,
                upAmount, upRated, upMbar, downAmount, downRated, downMbar);
    }

    private static boolean isReverseBlocked(boolean oneWay, boolean steam, int moved, int decayTicks,
            int upAmount, int upRated, int upMbar, int downAmount, int downRated, int downMbar) {
        if (!oneWay || moved != 0 || decayTicks > 0 || downAmount <= 0) {
            return false;
        }
        if (steam) {
            return downMbar >= upMbar + 100;
        }
        if (upRated <= 0 || downRated <= 0) {
            return false;
        }
        double upFill = (double) upAmount / (double) upRated;
        double downFill = (double) downAmount / (double) downRated;
        return downFill >= upFill + 0.05;
    }

    private static int transferSegment(SteamSegment source, SteamSegment dest, int amount) {
        if (amount <= 0) {
            return 0;
        }
        MoltaFluidStack template = source.getFluidTemplate();
        if (template.isEmpty()) {
            return 0;
        }
        MoltaFluidStack offer = template.copyWithAmount(amount);
        int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE, amount);
        if (accepted <= 0) {
            return 0;
        }
        offer.setAmount(accepted);
        MoltaFluidStack drained = source.drain(offer, MoltaFluidHandler.FluidAction.EXECUTE, accepted);
        if (drained.isEmpty()) {
            return 0;
        }
        int filled = dest.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE, drained.getAmount());
        if (filled < drained.getAmount()) {
            MoltaFluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - filled);
            source.fill(leftover, MoltaFluidHandler.FluidAction.EXECUTE, leftover.getAmount());
        }
        return filled;
    }

    private void tickHandlerTransfer(Direction facing) {
        if (remainingTickBudget <= 0) {
            reverseBlocked = false;
            return;
        }
        MoltaFluidHandler upstream = exitHandler(facing);
        MoltaFluidHandler downstream = exitHandler(facing.getOpposite());
        TankView upView = tankView(upstream);
        TankView downView = tankView(downstream);
        if (upView == null || downView == null) {
            reverseBlocked = false;
            return;
        }
        MoltaFluidStack upFluid = upView.fluid();
        MoltaFluidStack downFluid = downView.fluid();
        if ((!upFluid.isEmpty() && !downFluid.isEmpty() && !upFluid.isFluidEqual(downFluid))
                || (upFluid.isEmpty() && downFluid.isEmpty())) {
            reverseBlocked = false;
            return;
        }
        boolean oneWay = isOneWay();
        int stage = getEffectiveStage();
        boolean steam = PressureRegulatorBlockEntity.isSteamFluid(upFluid)
                || PressureRegulatorBlockEntity.isSteamFluid(downFluid);
        int upAmount = upFluid.getAmount();
        int downAmount = downFluid.getAmount();
        int upCap = upView.capacity();
        int downCap = downView.capacity();
        int upMbar = 0;
        int downMbar = 0;
        int amount;
        if (steam) {
            upMbar = barMbar(upFluid, upCap);
            downMbar = barMbar(downFluid, downCap);
            amount = ValveOpeningLogic.computeSteamTransferMb(upAmount, upCap, upMbar,
                    downAmount, downCap, downMbar, stage, oneWay, MAX_FLOW_MB_PER_TICK);
        } else {
            amount = ValveOpeningLogic.computeLiquidTransferMb(upAmount, upCap,
                    downAmount, downCap, stage, oneWay, MAX_FLOW_MB_PER_TICK);
        }
        if (amount > remainingTickBudget) {
            amount = remainingTickBudget;
        } else if (amount < -remainingTickBudget) {
            amount = -remainingTickBudget;
        }
        int moved = 0;
        if (amount > 0) {
            moved = transferHandler(upstream, upFluid, downstream, amount);
        } else if (amount < 0) {
            moved = -transferHandler(downstream, downFluid, upstream, -amount);
        }
        if (moved != 0) {
            remainingTickBudget = Math.max(0, remainingTickBudget - Math.abs(moved));
            recordFlow(moved > 0 ? facing.ordinal() : facing.getOpposite().ordinal());
            setChanged();
        }
        reverseBlocked = isReverseBlocked(oneWay, steam, moved, flowDecayTicks,
                upAmount, upCap, upMbar, downAmount, downCap, downMbar);
    }

    private static int transferHandler(MoltaFluidHandler source, MoltaFluidStack sourceFluid,
            MoltaFluidHandler dest, int amount) {
        if (source == null || dest == null || sourceFluid == null || sourceFluid.isEmpty() || amount <= 0) {
            return 0;
        }
        MoltaFluidStack offer = sourceFluid.copyWithAmount(Math.min(amount, sourceFluid.getAmount()));
        int accepted = dest.fill(offer, MoltaFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            return 0;
        }
        MoltaFluidStack request = offer.copyWithAmount(Math.min(accepted, offer.getAmount()));
        MoltaFluidStack drained = source.drain(request, MoltaFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return 0;
        }
        int filled = dest.fill(drained, MoltaFluidHandler.FluidAction.EXECUTE);
        if (filled < drained.getAmount()) {
            MoltaFluidStack leftover = drained.copy();
            leftover.setAmount(drained.getAmount() - filled);
            source.fill(leftover, MoltaFluidHandler.FluidAction.EXECUTE);
        }
        return filled;
    }

    @Nullable
    private static TankView tankView(@Nullable MoltaFluidHandler handler) {
        if (handler == null) {
            return null;
        }
        int bestTank = -1;
        int bestCap = 0;
        int tanks = handler.getTanks();
        for (int i = 0; i < tanks; i++) {
            int cap = handler.getTankCapacity(i);
            if (cap > bestCap) {
                bestCap = cap;
                bestTank = i;
            }
        }
        if (bestTank < 0) {
            return null;
        }
        MoltaFluidStack fluid = handler.getFluidInTank(bestTank);
        return new TankView(bestTank, fluid == null ? MoltaFluidStack.EMPTY : fluid, bestCap);
    }

    private static int barMbar(MoltaFluidStack fluid, int capacity) {
        if (fluid.isEmpty() || capacity <= 0) {
            return 0;
        }
        double bar = SteamPressureLogic.computeBar(fluid.getAmount(), capacity,
                PressureRegulatorBlockEntity.isSuperheatedFluid(fluid), 0, 0.0);
        return (int) Math.round(bar * 1000.0);
    }

    private void recordFlow(int directionOrdinal) {
        lastFlowDirOrdinal = directionOrdinal;
        flowDecayTicks = 12;
    }

    private static int clampInt(long value) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, value));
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

        /** Pool delegation while fully open and bidirectional. */
        private SteamSegment pool() {
            if (!isPoolMember() || !onAxis(side)) {
                return null;
            }
            return ensurePoolSegment();
        }

        private boolean poolBoundaryHandledByTicker() {
            if (isPoolMember() || getEffectiveStage() <= 0
                    || !(level instanceof ServerLevel serverLevel)) {
                return false;
            }
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            return hasBothSideSegments(serverLevel, facing);
        }

        private MoltaFluidHandler through() {
            if (!isOpen() || !onAxis(side)) {
                return null;
            }
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            Direction entry = side != null ? side : facing;
            return exitHandler(entry);
        }

        private boolean faceAllowsFill() {
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            return ValveOpeningLogic.canFillFrom(side == null ? -1 : side.ordinal(),
                    facing.ordinal(), facing.getOpposite().ordinal(), isOneWay());
        }

        private boolean faceAllowsDrain() {
            Direction facing = getBlockState().getValue(CopperValveBlock.FACING);
            return ValveOpeningLogic.canDrainFrom(side == null ? -1 : side.ordinal(),
                    facing.ordinal(), isOneWay());
        }

        private int rateCap() {
            return ValveOpeningLogic.rateCapMbPerTick(getEffectiveStage(), MAX_FLOW_MB_PER_TICK);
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
            if (!faceAllowsFill()) {
                return false;
            }
            MoltaFluidHandler exit = through();
            return exit != null && exit.isFluidValid(tank, stack);
        }

        @Override
        public int fill(MoltaFluidStack resource, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                if (!faceAllowsFill()) {
                    return 0;
                }
                int filled = segment.fill(resource, action, rateCap());
                if (action.execute() && filled > 0) {
                    notifyChanged();
                }
                return filled;
            }
            if (!faceAllowsFill() || poolBoundaryHandledByTicker()) {
                return 0;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return 0;
            }
            int cap = Math.min(rateCap(), remainingTickBudget);
            if (cap <= 0) {
                return 0;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(cap, capped.getAmount()));
            int filled = exit.fill(capped, action);
            if (action.execute() && filled > 0) {
                remainingTickBudget = Math.max(0, remainingTickBudget - filled);
            }
            return filled;
        }

        @Override
        public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                if (!faceAllowsDrain()) {
                    return MoltaFluidStack.EMPTY;
                }
                MoltaFluidStack drained = segment.drain(resource, action, rateCap());
                if (action.execute() && !drained.isEmpty()) {
                    notifyChanged();
                }
                return drained;
            }
            if (!faceAllowsDrain() || poolBoundaryHandledByTicker()) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            int cap = Math.min(rateCap(), remainingTickBudget);
            if (cap <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack capped = resource.copy();
            capped.setAmount(Math.min(cap, capped.getAmount()));
            MoltaFluidStack drained = exit.drain(capped, action);
            if (action.execute() && !drained.isEmpty()) {
                remainingTickBudget = Math.max(0, remainingTickBudget - drained.getAmount());
            }
            return drained;
        }

        @Override
        public MoltaFluidStack drain(int maxDrain, FluidAction action) {
            SteamSegment segment = pool();
            if (segment != null) {
                if (!faceAllowsDrain()) {
                    return MoltaFluidStack.EMPTY;
                }
                MoltaFluidStack drained = segment.drain(maxDrain, action, rateCap());
                if (action.execute() && !drained.isEmpty()) {
                    notifyChanged();
                }
                return drained;
            }
            if (!faceAllowsDrain() || poolBoundaryHandledByTicker()) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidHandler exit = through();
            if (exit == null) {
                return MoltaFluidStack.EMPTY;
            }
            int cap = Math.min(rateCap(), remainingTickBudget);
            if (cap <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            MoltaFluidStack drained = exit.drain(Math.min(cap, maxDrain), action);
            if (action.execute() && !drained.isEmpty()) {
                remainingTickBudget = Math.max(0, remainingTickBudget - drained.getAmount());
            }
            return drained;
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
