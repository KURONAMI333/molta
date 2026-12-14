package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.AbstractPipeBlock;
import com.kuronami.molta.registry.block.CastIronItemPipeBlock;
import com.kuronami.molta.registry.block.PipeConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Routes items from EXTRACT faces through the connected item-pipe network
 * (BFS, at most {@link #MAX_NETWORK_NODES} pipes) into NORMAL-connected
 * neighbouring inventories. Runs every 10 ticks and moves at most
 * {@link #MAX_ITEMS_PER_RUN} items per run.
 */
public class ItemPipeBlockEntity extends BlockEntity implements IPipeBlockedFaces {
    private int blockedMask;
    public static final int MAX_NETWORK_NODES = 64;
    public static final int MAX_ITEMS_PER_RUN = 8;
    public static final int INTERVAL_TICKS = 10;

    protected final int maxItemsPerRun;
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> caches =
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("BlockedMask", blockedMask);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        blockedMask = tag.getInt("BlockedMask");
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
            IItemHandler source = handler(dir, serverLevel);
            if (source == null) {
                continue;
            }
            budget -= extractAndRoute(serverLevel, source, budget);
        }
    }

    private int extractAndRoute(ServerLevel serverLevel, IItemHandler source, int budget) {
        int moved = 0;
        List<IItemHandler> destinations = collectDestinations(serverLevel);
        if (destinations.isEmpty()) {
            return 0;
        }
        for (int slot = 0; slot < source.getSlots() && moved < budget; slot++) {
            ItemStack simulated = source.extractItem(slot, budget - moved, true);
            if (simulated.isEmpty()) {
                continue;
            }
            ItemStack remainder = simulated.copy();
            for (IItemHandler dest : destinations) {
                remainder = ItemHandlerHelper.insertItem(dest, remainder, true);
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
            for (IItemHandler dest : destinations) {
                left = ItemHandlerHelper.insertItem(dest, left, false);
                if (left.isEmpty()) {
                    break;
                }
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
        List<IItemHandler> destinations = collectDestinations(serverLevel, excluded);
        ItemStack remainder = stack;
        for (IItemHandler dest : destinations) {
            remainder = ItemHandlerHelper.insertItem(dest, remainder, simulate);
            if (remainder.isEmpty()) {
                break;
            }
        }
        return remainder;
    }

    /** NORMAL-connected non-pipe inventories reachable through the pipe BFS. */
    private List<IItemHandler> collectDestinations(ServerLevel serverLevel) {
        return collectDestinations(serverLevel, null);
    }

    private List<IItemHandler> collectDestinations(ServerLevel serverLevel, @Nullable BlockPos excludedPos) {
        List<IItemHandler> destinations = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        visited.add(worldPosition.immutable());
        queue.add(worldPosition);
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
                BlockState neighborState = serverLevel.getBlockState(neighborPos);
                if (neighborState.getBlock() instanceof CastIronItemPipeBlock) {
                    if (visited.add(neighborPos.immutable())) {
                        queue.add(neighborPos);
                    }
                } else if (!neighborPos.equals(excludedPos)) {
                    IItemHandler handler = serverLevel.getCapability(
                            Capabilities.ItemHandler.BLOCK, neighborPos, dir.getOpposite());
                    if (handler != null) {
                        destinations.add(handler);
                    }
                }
            }
        }
        return destinations;
    }

    private IItemHandler handler(Direction dir, ServerLevel serverLevel) {
        BlockCapabilityCache<IItemHandler, Direction> cache = caches.computeIfAbsent(dir,
                d -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, serverLevel,
                        worldPosition.relative(d), d.getOpposite()));
        return cache.getCapability();
    }
}
