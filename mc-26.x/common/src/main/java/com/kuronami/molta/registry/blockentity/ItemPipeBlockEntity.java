package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.logic.FilterStockLogic;
import com.kuronami.molta.logic.RoundRobinCursorLogic;
import com.kuronami.molta.logic.TubePathLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronItemPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaTransfer;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.kuronami.molta.transfer.BlockItemCache;
/**
 * Routes items from EXTRACT faces through the connected item-pipe network
 * (BFS, at most {@link #MAX_NETWORK_NODES} pipes) into NORMAL-connected
 * neighbouring inventories. Runs every 10 ticks and moves at most
 * {@link #MAX_ITEMS_PER_RUN} items per run.
 */
public class ItemPipeBlockEntity extends BlockEntity implements IPipeBlockedFaces {
    private int blockedMask;
    private boolean roundRobin;
    private int roundRobinCursor;
    public static final int MAX_NETWORK_NODES = 64;
    public static final int MAX_ITEMS_PER_RUN = 8;
    public static final int INTERVAL_TICKS = 10;

    protected final int maxItemsPerRun;
    private final Map<Direction, BlockItemCache> caches =
            new EnumMap<>(Direction.class);

    public ItemPipeBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.ITEM_PIPE.get(), pos, state, MAX_ITEMS_PER_RUN);
    }

    protected ItemPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int maxItemsPerRun) {
        super(type, pos, state);
        this.maxItemsPerRun = maxItemsPerRun;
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

    public boolean isRoundRobin() {
        return roundRobin;
    }

    public void setRoundRobin(boolean roundRobin) {
        if (this.roundRobin != roundRobin) {
            this.roundRobin = roundRobin;
            setChanged();
        }
    }

    /** Flips round-robin routing and returns the new state. */
    public boolean toggleRoundRobin() {
        setRoundRobin(!roundRobin);
        return roundRobin;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("BlockedMask", blockedMask);
        if (roundRobin) {
            output.putBoolean("RoundRobin", true);
        }
        if (roundRobinCursor > 0) {
            output.putInt("RoundRobinCursor", roundRobinCursor);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        blockedMask = input.getIntOr("BlockedMask", 0);
        roundRobin = input.getBooleanOr("RoundRobin", false);
        roundRobinCursor = Math.max(0, input.getIntOr("RoundRobinCursor", 0));
    }
    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        int budget = maxItemsPerRun;
        for (Direction dir : Direction.values()) {
            if (budget <= 0 || connection(dir) != PipeConnection.EXTRACT) {
                continue;
            }
            MoltaItemHandler source = handler(dir, serverLevel);
            if (source == null) {
                continue;
            }
            budget -= extractAndRoute(serverLevel, source, budget);
        }
    }

    /**
     * One reachable destination inventory: its handler, the arrival pipe
     * feeding it, and the direction steps from this pipe to that arrival pipe.
     */
    public record Destination(MoltaItemHandler handler, BlockPos pipePos, byte[] dirSteps, int priority) {
    }

    private int extractAndRoute(ServerLevel serverLevel, MoltaItemHandler source, int budget) {
        int moved = 0;
        List<Destination> destinations = collectDestinationsWithPaths(serverLevel);
        if (destinations.isEmpty()) {
            return 0;
        }
        int[] priorities = prioritiesOf(destinations);
        Set<BlockPos> notified = new LinkedHashSet<>();
        for (int slot = 0; slot < source.getSlots() && moved < budget; slot++) {
            ItemStack simulated = source.extractItem(slot, budget - moved, true);
            if (simulated.isEmpty()) {
                continue;
            }
            int[] order = RoundRobinCursorLogic.orderedIndicesByPriority(priorities, roundRobinCursor, roundRobin);
            ItemStack remainder = simulated.copy();
            for (int destIndex : order) {
                remainder = MoltaTransfer.insertItem(destinations.get(destIndex).handler(), remainder, true);
                if (remainder.isEmpty()) {
                    break;
                }
            }
            int insertable = simulated.getCount() - remainder.getCount();
            if (insertable <= 0) {
                continue;
            }
            ItemStack extracted = source.extractItem(slot, insertable, false);
            if (extracted.isEmpty()) {
                continue;
            }
            ItemStack left = extracted;
            int lastUsed = -1;
            for (int destIndex : order) {
                Destination dest = destinations.get(destIndex);
                int before = left.getCount();
                left = MoltaTransfer.insertItem(dest.handler(), left, false);
                if (left.getCount() < before) {
                    lastUsed = destIndex;
                    if (notified.add(dest.pipePos())) {
                        notifyTubeTransit(serverLevel, dest, extracted);
                    }
                }
                if (left.isEmpty()) {
                    break;
                }
            }
            if (roundRobin && lastUsed >= 0) {
                roundRobinCursor = RoundRobinCursorLogic.advanceCursor(roundRobinCursor, destinations.size(), lastUsed);
                setChanged();
            }
            if (!left.isEmpty()) {
                ItemEntity entity = new ItemEntity(serverLevel,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, left);
                serverLevel.addFreshEntity(entity);
            }
            moved += extracted.getCount() - left.getCount();
        }
        return moved;
    }

    /** Sends one lightweight transit packet for a destination that really accepted items. */
    private void notifyTubeTransit(ServerLevel serverLevel, Destination dest, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemId == null) {
            return;
        }
        ModNetworking.sendTubeTransit(serverLevel, worldPosition, dest.dirSteps(), itemId);
    }

    /**
     * Offers {@code stack} to every NORMAL-connected inventory reachable
     * through this pipe network (BFS over NORMAL pipe-pipe faces), excluding
     * the neighbour on {@code fromSide} (the sender side, e.g. an item
     * filter feeding this pipe). Simulates first into each destination in
     * turn, then really inserts when {@code simulate} is false. Returns the
     * remainder that no destination accepted.
     *
     * @param fromSide direction from this pipe toward the sender, or
     *                 {@code null} to exclude no neighbour
     */
    public ItemStack pushIntoNetwork(ItemStack stack, @Nullable Direction fromSide, boolean simulate) {
        if (stack.isEmpty() || level == null || !(level instanceof ServerLevel serverLevel)) {
            return stack;
        }
        BlockPos excluded = fromSide == null ? null : worldPosition.relative(fromSide).immutable();
        List<Destination> destinations = collectDestinationsWithPaths(serverLevel, excluded);
        if (destinations.isEmpty()) {
            return stack;
        }
        int[] order = RoundRobinCursorLogic.orderedIndicesByPriority(
                prioritiesOf(destinations), roundRobinCursor, roundRobin);
        ItemStack remainder = stack;
        int lastUsed = -1;
        for (int destIndex : order) {
            Destination dest = destinations.get(destIndex);
            int before = remainder.getCount();
            remainder = MoltaTransfer.insertItem(dest.handler(), remainder, simulate);
            if (remainder.getCount() < before) {
                lastUsed = destIndex;
                if (!simulate) {
                    notifyTubeTransit(serverLevel, dest, stack);
                }
            }
            if (remainder.isEmpty()) {
                break;
            }
        }
        if (!simulate && roundRobin && lastUsed >= 0) {
            roundRobinCursor = RoundRobinCursorLogic.advanceCursor(roundRobinCursor, destinations.size(), lastUsed);
            setChanged();
        }
        return remainder;
    }

    /**
     * Counts items matching {@code template} (item type only) in every NORMAL
     * destination reachable through this pipe network, optionally skipping
     * the neighbour on {@code excludedSide}.
     */
    public int countMatching(ItemStack template, @Nullable Direction excludedSide) {
        if (template == null || template.isEmpty() || level == null || !(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        BlockPos excluded = excludedSide == null ? null : worldPosition.relative(excludedSide).immutable();
        int total = 0;
        for (Destination dest : collectDestinationsWithPaths(serverLevel, excluded)) {
            MoltaItemHandler handler = dest.handler();
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && ItemStack.isSameItem(stack, template)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    private static int[] prioritiesOf(List<Destination> destinations) {
        int[] priorities = new int[destinations.size()];
        for (int i = 0; i < priorities.length; i++) {
            priorities[i] = destinations.get(i).priority();
        }
        return priorities;
    }

    /** NORMAL-connected non-pipe inventories reachable through the pipe BFS, with their routes. */
    public List<Destination> collectDestinationsWithPaths(ServerLevel serverLevel) {
        return collectDestinationsWithPaths(serverLevel, null);
    }

    /**
     * BFS over NORMAL pipe-pipe faces. Records the parent of every visited
     * pipe so each destination can rebuild its route, and never probes an
     * unloaded chunk (guarded by {@code isLoaded} before any state read).
     */
    public List<Destination> collectDestinationsWithPaths(ServerLevel serverLevel,
            @Nullable BlockPos excludedPos) {
        List<Destination> destinations = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> seenTargets = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        BlockPos start = worldPosition.immutable();
        visited.add(start);
        queue.add(start);
        while (!queue.isEmpty() && visited.size() <= MAX_NETWORK_NODES) {
            BlockPos pipePos = queue.poll();
            BlockState pipeState = serverLevel.getBlockState(pipePos);
            if (!(pipeState.getBlock() instanceof CastIronItemPipeBlock)) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                if (pipeState.getValue(AbstractPipeBlock.property(dir)) != PipeConnection.NORMAL) {
                    continue;
                }
                BlockPos neighborPos = pipePos.relative(dir);
                if (!serverLevel.isLoaded(neighborPos)) {
                    continue;
                }
                BlockState neighborState = serverLevel.getBlockState(neighborPos);
                if (neighborState.getBlock() instanceof CastIronItemPipeBlock) {
                    BlockPos neighborImmutable = neighborPos.immutable();
                    if (visited.add(neighborImmutable)) {
                        parent.put(neighborImmutable, pipePos.immutable());
                        queue.add(neighborPos);
                    }
                } else if (!neighborPos.equals(excludedPos)) {
                    BlockPos targetKey = canonicalTargetPos(neighborPos, neighborState);
                    if (!seenTargets.add(targetKey)) {
                        continue;
                    }
                    MoltaItemHandler handler = MoltaTransfer.get().findBlockItem(serverLevel, neighborPos, dir.getOpposite());
                    if (handler != null) {
                        var be = serverLevel.getBlockEntity(neighborPos);
                        int priority;
                        if (be instanceof ItemFilterBlockEntity filter) {
                            priority = filter.getPriority();
                        } else if (be instanceof SlagDrainBlockEntity) {
                            priority = FilterStockLogic.PRIORITY_OVERFLOW;
                        } else {
                            priority = FilterStockLogic.PRIORITY_NORMAL;
                        }
                        destinations.add(new Destination(handler, pipePos.immutable(),
                                reconstructPath(parent, start, pipePos), priority));
                    }
                }
            }
        }
        destinations.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        return destinations;
    }

    /**
     * Normalizes a destination block position so two pipe faces touching the
     * same inventory (including both halves of a double chest) count once.
     */
    private static BlockPos canonicalTargetPos(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                && state.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)) {
            var type = state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE);
            if (type != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                Direction connected = net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state);
                BlockPos other = pos.relative(connected);
                return pos.compareTo(other) <= 0 ? pos.immutable() : other.immutable();
            }
        }
        return pos.immutable();
    }

    private static TubePathLogic.P toPure(BlockPos pos) {
        return new TubePathLogic.P(pos.getX(), pos.getY(), pos.getZ());
    }

    private static byte[] reconstructPath(Map<BlockPos, BlockPos> parent, BlockPos start, BlockPos end) {
        Map<TubePathLogic.P, TubePathLogic.P> pureParent = new HashMap<>();
        for (Map.Entry<BlockPos, BlockPos> entry : parent.entrySet()) {
            pureParent.put(toPure(entry.getKey()), toPure(entry.getValue()));
        }
        return TubePathLogic.reconstruct(pureParent, toPure(start), toPure(end));
    }

    private MoltaItemHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockItemCache cache = caches.computeIfAbsent(dir,
                d -> MoltaTransfer.get().createItemCache( serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }
}
