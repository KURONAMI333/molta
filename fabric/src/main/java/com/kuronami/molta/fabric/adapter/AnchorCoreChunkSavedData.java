package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Dedicated region-ticket manager for {@link AnchorCoreBlockEntity} on Fabric.
 *
 * <p>Uses a private {@link TicketType} ({@code molta_anchor_core}) instead of
 * {@link ServerLevel#setChunkForced} so anchor cores never collide with
 * {@code /forceload}, multiple overlapping anchor cores share ref-counted
 * tickets cleanly, and active tickets are restored on world reload.</p>
 */
public final class AnchorCoreChunkSavedData extends SavedData {

    private static final String DATA_NAME = "molta_anchor_core_tickets";
    /** Distance 2 -> ticket level 31 (ENTITY_TICKING), matching vanilla forced chunks. */
    private static final int TICKET_DISTANCE = 2;

    public static final TicketType<ChunkPos> ANCHOR_TICKET = TicketType.create(
            "molta_anchor_core", Comparator.comparingLong(ChunkPos::toLong));

    private static final SavedData.Factory<AnchorCoreChunkSavedData> FACTORY = new SavedData.Factory<>(
            AnchorCoreChunkSavedData::new,
            AnchorCoreChunkSavedData::load,
            null);

    /** owner BlockPos.asLong() -> set of ChunkPos.toLong() */
    private final Map<Long, Set<Long>> ownerToChunks = new HashMap<>();
    /** chunk ChunkPos.toLong() -> active owner refcount */
    private final Map<Long, Integer> chunkRefCounts = new HashMap<>();

    public AnchorCoreChunkSavedData() {
    }

    public static AnchorCoreChunkSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add) {
        get(level).updateTicket(level, ownerPos.asLong(), ChunkPos.asLong(chunkX, chunkZ), add);
    }

    /** Re-applies all persisted anchor tickets when a level loads, pruning stale owners if their chunk is loaded. */
    public static void reapplyTickets(ServerLevel level) {
        AnchorCoreChunkSavedData data = get(level);
        if (data.ownerToChunks.isEmpty()) {
            return;
        }
        boolean modified = false;
        Iterator<Map.Entry<Long, Set<Long>>> it = data.ownerToChunks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Set<Long>> entry = it.next();
            BlockPos ownerPos = BlockPos.of(entry.getKey());
            if (level.isLoaded(ownerPos) && !(level.getBlockEntity(ownerPos) instanceof AnchorCoreBlockEntity)) {
                it.remove();
                modified = true;
            }
        }
        if (modified) {
            data.rebuildRefCounts();
            data.setDirty();
        }
        for (Long chunkLong : data.chunkRefCounts.keySet()) {
            ChunkPos chunkPos = new ChunkPos(chunkLong);
            level.getChunkSource().addRegionTicket(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE, chunkPos);
        }
    }

    public boolean isChunkAnchored(ChunkPos chunkPos) {
        return chunkRefCounts.getOrDefault(chunkPos.toLong(), 0) > 0;
    }

    public int anchoredChunkCount() {
        return chunkRefCounts.size();
    }

    public int ownerRefCount(ChunkPos chunkPos) {
        return chunkRefCounts.getOrDefault(chunkPos.toLong(), 0);
    }

    private void updateTicket(ServerLevel level, long ownerLong, long chunkLong, boolean add) {
        if (add) {
            Set<Long> chunks = ownerToChunks.computeIfAbsent(ownerLong, k -> new HashSet<>());
            if (chunks.add(chunkLong)) {
                int prev = chunkRefCounts.getOrDefault(chunkLong, 0);
                chunkRefCounts.put(chunkLong, prev + 1);
                if (prev == 0) {
                    ChunkPos chunkPos = new ChunkPos(chunkLong);
                    level.getChunkSource().addRegionTicket(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE, chunkPos);
                }
                setDirty();
            }
        } else {
            Set<Long> chunks = ownerToChunks.get(ownerLong);
            if (chunks == null || !chunks.remove(chunkLong)) {
                return;
            }
            if (chunks.isEmpty()) {
                ownerToChunks.remove(ownerLong);
            }
            int prev = chunkRefCounts.getOrDefault(chunkLong, 0);
            if (prev <= 1) {
                chunkRefCounts.remove(chunkLong);
                ChunkPos chunkPos = new ChunkPos(chunkLong);
                level.getChunkSource().removeRegionTicket(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE, chunkPos);
            } else {
                chunkRefCounts.put(chunkLong, prev - 1);
            }
            setDirty();
        }
    }

    private void rebuildRefCounts() {
        chunkRefCounts.clear();
        for (Set<Long> chunks : ownerToChunks.values()) {
            for (Long chunkLong : chunks) {
                chunkRefCounts.merge(chunkLong, 1, Integer::sum);
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag owners = new ListTag();
        for (Map.Entry<Long, Set<Long>> entry : ownerToChunks.entrySet()) {
            CompoundTag ownerTag = new CompoundTag();
            ownerTag.putLong("Owner", entry.getKey());
            ownerTag.putLongArray("Chunks", entry.getValue().stream().mapToLong(Long::longValue).toArray());
            owners.add(ownerTag);
        }
        tag.put("Owners", owners);
        return tag;
    }

    private static AnchorCoreChunkSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        AnchorCoreChunkSavedData data = new AnchorCoreChunkSavedData();
        ListTag owners = tag.getList("Owners", Tag.TAG_COMPOUND);
        for (int i = 0; i < owners.size(); i++) {
            CompoundTag ownerTag = owners.getCompound(i);
            long owner = ownerTag.getLong("Owner");
            long[] chunks = ownerTag.getLongArray("Chunks");
            if (chunks.length == 0) {
                continue;
            }
            Set<Long> set = new HashSet<>(chunks.length);
            for (long c : chunks) {
                set.add(c);
            }
            data.ownerToChunks.put(owner, set);
        }
        data.rebuildRefCounts();
        return data;
    }
}
