package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronFluidPipeBlock;
import com.kuronami.molta.registry.block.CopperValveBlock;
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
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * One fluid pipe segment: a 1,000 mB buffer locked to a single fluid,
 * moving at most 200 mB/t. EXTRACT faces pull from the neighbouring
 * handler; NORMAL faces push into neighbouring handlers (pipes, open
 * valves, tanks). A closed valve returns 0 from its handler, which stops
 * the flow on that side of the network.
 */
public class FluidPipeBlockEntity extends BlockEntity implements IPipeBlockedFaces {
    private int blockedMask;
    public static final int CAPACITY_MB = 1000;
    public static final int MAX_FLOW_MB_PER_TICK = 200;

    protected final int maxFlowMbPerTick;
    private final FluidTank tank;
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> caches =
            new EnumMap<>(Direction.class);
    private Fluid lastSyncedFluid;
    private int lastSyncedAmount = -1;
    private long lastSyncTick = -100L;
    private FluidStack visualFlowFluid = FluidStack.EMPTY;
    private int visualFlowTicks = 0;

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.FLUID_PIPE.get(), pos, state, MAX_FLOW_MB_PER_TICK);
    }

    protected FluidPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int maxFlowMbPerTick) {
        super(type, pos, state);
        this.maxFlowMbPerTick = maxFlowMbPerTick;
        this.tank = new FluidTank(CAPACITY_MB, stack -> {
            FluidStack current = currentFluid();
            return current.isEmpty() || current.isFluidEqual(stack);
        });
    }

    private FluidStack currentFluid() {
        return tank == null ? FluidStack.EMPTY : tank.getFluid();
    }

    public FluidTank getTank() {
        return tank;
    }

    public int getFluidAmount() {
        return tank.getFluidAmount();
    }

    /** Fluid shown inside the transparent glass pipe (buffered or actively streaming). */
    public FluidStack getRenderFluid() {
        if (!tank.isEmpty()) {
            return tank.getFluid();
        }
        return visualFlowFluid;
    }

    private void recordVisualFlow(FluidStack stack) {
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

    /** External handler as seen from {@code side} (null = no specific face). */
    public IFluidHandler handler(@Nullable Direction side) {
        return new PipeHandler(side);
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (tank.getFluidAmount() > 0) {
            recordVisualFlow(tank.getFluid());
        } else if (visualFlowTicks > 0) {
            visualFlowTicks--;
            if (visualFlowTicks == 0) {
                visualFlowFluid = FluidStack.EMPTY;
            }
        }
        int budget = maxFlowMbPerTick;

        // Pull in through EXTRACT faces.
        for (Direction dir : Direction.values()) {
            if (budget <= 0 || tank.getSpace() <= 0 || connection(dir) != PipeConnection.EXTRACT) {
                continue;
            }
            IFluidHandler source = handler(dir, serverLevel);
            if (source == null) {
                continue;
            }
            int want = Math.min(budget, tank.getSpace());
            FluidStack simulated = source.drain(want, IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty()) {
                continue;
            }
            if (tank.fill(simulated, IFluidHandler.FluidAction.SIMULATE) <= 0) {
                continue;
            }
            FluidStack drained = source.drain(simulated.getAmount(), IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            int accepted = tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            budget -= accepted;
            setChanged();
        }

        // Push out through NORMAL faces, sharing the remaining budget.
        if (tank.getFluidAmount() <= 0) {
            maybeSyncClient(serverLevel);
            return;
        }
        int exits = 0;
        for (Direction dir : Direction.values()) {
            if (connection(dir) == PipeConnection.NORMAL) {
                exits++;
            }
        }
        if (exits == 0) {
            maybeSyncClient(serverLevel);
            return;
        }
        int remaining = Math.min(maxFlowMbPerTick, tank.getFluidAmount());
        for (Direction dir : Direction.values()) {
            if (remaining <= 0 || connection(dir) != PipeConnection.NORMAL) {
                continue;
            }
            BlockPos neighborPos = worldPosition.relative(dir);
            if (!serverLevel.isLoaded(neighborPos)) {
                continue;
            }
            // A neighbouring pipe only receives on a face it connects back on.
            BlockState neighborState = serverLevel.getBlockState(neighborPos);
            if (neighborState.getBlock() instanceof CastIronFluidPipeBlock
                    && neighborState.getValue(AbstractPipeBlock.property(dir.getOpposite())) == PipeConnection.NONE) {
                continue;
            }
            IFluidHandler dest = handler(dir, serverLevel);
            if (dest == null) {
                continue;
            }
            int share = Math.max(1, remaining / exits);
            // Inside the pipe network, flow equalises between segments without oscillating back and forth.
            if (neighborState.getBlock() instanceof CastIronFluidPipeBlock
                    || neighborState.getBlock() instanceof CopperValveBlock) {
                int destAmount = dest.getTanks() > 0 ? dest.getFluidInTank(0).getAmount() : 0;
                int diff = tank.getFluidAmount() - destAmount;
                if (diff <= 0) {
                    continue;
                }
                share = Math.min(share, Math.max(1, (diff + 1) / 2));
            }
            FluidStack offer = tank.getFluid().copy();
            offer.setAmount(Math.min(share, offer.getAmount()));
            int accepted = dest.fill(offer, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack toMove = offer.copy();
            toMove.setAmount(accepted);
            int moved = dest.fill(toMove, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                remaining -= moved;
                setChanged();
            }
        }
        maybeSyncClient(serverLevel);
    }

    /** Sends the rendered fluid to clients when it changes enough, at most every 4 ticks. */
    private void maybeSyncClient(ServerLevel serverLevel) {
        FluidStack fluid = getRenderFluid();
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

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = super.getUpdateTag(provider);
        saveAdditional(tag, provider);
        if (tank.isEmpty() && !visualFlowFluid.isEmpty()) {
            tag.put("VisualFluid", visualFlowFluid.saveOptional(provider));
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private IFluidHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IFluidHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("BlockedMask", blockedMask);
        tag.put("Tank", tank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        blockedMask = tag.getInt("BlockedMask");
        if (tag.contains("Tank")) {
            tank.readFromNBT(provider, tag.getCompound("Tank"));
        } else {
            tank.setFluid(FluidStack.EMPTY);
        }
        if (tag.contains("VisualFluid")) {
            visualFlowFluid = FluidStack.parseOptional(provider, tag.getCompound("VisualFluid"));
            visualFlowTicks = visualFlowFluid.isEmpty() ? 0 : 12;
        } else {
            visualFlowFluid = FluidStack.EMPTY;
            visualFlowTicks = 0;
        }
        FluidStack rendered = getRenderFluid();
        lastSyncedFluid = rendered.isEmpty() ? null : rendered.getFluid();
        lastSyncedAmount = rendered.getAmount();
        lastSyncTick = -100L;
    }

    /** Capability view from one face; capped at {@link #MAX_FLOW_MB_PER_TICK} per call. */
    private final class PipeHandler implements IFluidHandler {
        private final Direction side;

        private PipeHandler(@Nullable Direction side) {
            this.side = side;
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
        public FluidStack getFluidInTank(int tankIndex) {
            return tank.getFluidInTank(tankIndex);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            return tank.getTankCapacity(tankIndex);
        }

        @Override
        public boolean isFluidValid(int tankIndex, FluidStack stack) {
            return tank.isFluidValid(tankIndex, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!faceAllowsFill()) {
                return 0;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(maxFlowMbPerTick, capped.getAmount()));
            int filled = tank.fill(capped, action);
            if (action.execute() && filled > 0) {
                recordVisualFlow(capped);
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!faceAllowsDrain()) {
                return FluidStack.EMPTY;
            }
            FluidStack capped = resource.copy();
            capped.setAmount(Math.min(maxFlowMbPerTick, capped.getAmount()));
            return tank.drain(capped, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!faceAllowsDrain()) {
                return FluidStack.EMPTY;
            }
            return tank.drain(Math.min(maxFlowMbPerTick, maxDrain), action);
        }
    }
}
