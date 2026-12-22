package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AnchorCoreBlockEntity;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Dedicated region-ticket manager for {@link AnchorCoreBlockEntity} on Fabric.
 *
 * <p>Uses a private {@link TicketType} ({@code molta:anchor_core}) instead of
 * {@link ServerLevel#setChunkForced} so anchor cores never collide with
 * {@code /forceload}, multiple overlapping anchor cores share ref-counted
 * tickets cleanly, and active tickets are restored on world reload.</p>
 */
public final class AnchorCoreChunkSavedData extends SavedData {

    /** Distance 2 -> ticket level 31 (ENTITY_TICKING), matching vanilla forced chunks. */
    private static final int TICKET_DISTANCE = 2;

    public static final TicketType ANCHOR_TICKET = Registry.register(
            BuiltInRegistries.TICKET_TYPE,
            Identifier.fromNamespaceAndPath(Molta.MODID, "anchor_core"),
            new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION));

    private static final Codec<AnchorCoreChunkSavedData> CODEC = CompoundTag.CODEC.xmap(
            AnchorCoreChunkSavedData::load, AnchorCoreChunkSavedData::saveTag);

    private static final SavedDataType<AnchorCoreChunkSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Molta.MODID, "molta_anchor_core_tickets"),
            AnchorCoreChunkSavedData::new,
            CODEC,
            null);

    /** owner BlockPos.asLong() -> set of ChunkPos.pack() */
    private final Map<Long, Set<Long>> ownerToChunks = new HashMap<>();
    /** chunk ChunkPos.pack() -> active owner refcount */
    private final Map<Long, Integer> chunkRefCounts = new HashMap<>();

    public AnchorCoreChunkSavedData() {
    }

    /** Eagerly registers {@link #ANCHOR_TICKET} during mod init before registries freeze. */
    public static void bootstrap() {
        // Trigger static initialization of ANCHOR_TICKET.
        ANCHOR_TICKET.timeout();
    }

    public static AnchorCoreChunkSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static void forceChunk(ServerLevel level, BlockPos ownerPos, int chunkX, int chunkZ, boolean add) {
        get(level).updateTicket(level, ownerPos.asLong(), ChunkPos.pack(chunkX, chunkZ), add);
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
            ChunkPos chunkPos = ChunkPos.unpack(chunkLong);
            level.getChunkSource().addTicketWithRadius(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE);
        }
    }

    public boolean isChunkAnchored(ChunkPos chunkPos) {
        return chunkRefCounts.getOrDefault(chunkPos.pack(), 0) > 0;
    }

    public int anchoredChunkCount() {
        return chunkRefCounts.size();
    }

    public int ownerRefCount(ChunkPos chunkPos) {
        return chunkRefCounts.getOrDefault(chunkPos.pack(), 0);
    }

    private void updateTicket(ServerLevel level, long ownerLong, long chunkLong, boolean add) {
        if (add) {
            Set<Long> chunks = ownerToChunks.computeIfAbsent(ownerLong, k -> new HashSet<>());
            if (chunks.add(chunkLong)) {
                int prev = chunkRefCounts.getOrDefault(chunkLong, 0);
                chunkRefCounts.put(chunkLong, prev + 1);
                if (prev == 0) {
                    ChunkPos chunkPos = ChunkPos.unpack(chunkLong);
                    level.getChunkSource().addTicketWithRadius(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE);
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
                ChunkPos chunkPos = ChunkPos.unpack(chunkLong);
                level.getChunkSource().removeTicketWithRadius(ANCHOR_TICKET, chunkPos, TICKET_DISTANCE);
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

    private CompoundTag saveTag() {
        CompoundTag tag = new CompoundTag();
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

    private static AnchorCoreChunkSavedData load(CompoundTag tag) {
        AnchorCoreChunkSavedData data = new AnchorCoreChunkSavedData();
        ListTag owners = tag.getList("Owners").orElseGet(ListTag::new);
        for (int i = 0; i < owners.size(); i++) {
            CompoundTag ownerTag = owners.getCompound(i).orElse(null);
            if (ownerTag == null) {
                continue;
            }
            long owner = ownerTag.getLongOr("Owner", 0L);
            long[] chunks = ownerTag.getLongArray("Chunks").orElse(new long[0]);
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
