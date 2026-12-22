package com.kuronami.molta.fabric.adapter;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Overworld {@link SavedData} storing persistent per-player boolean flags on
 * Fabric (replaces NeoForge's {@code Player.PERSISTED_NBT_TAG}).
 */
public final class MoltaPlayerFlagsSavedData extends SavedData {

    private static final String DATA_NAME = "molta_player_flags";

    private static final SavedData.Factory<MoltaPlayerFlagsSavedData> FACTORY = new SavedData.Factory<>(
            MoltaPlayerFlagsSavedData::new,
            MoltaPlayerFlagsSavedData::load,
            null);

    private final Map<UUID, Set<String>> playerFlags = new HashMap<>();

    public MoltaPlayerFlagsSavedData() {
    }

    private static MoltaPlayerFlagsSavedData get(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static boolean hasFlag(ServerPlayer player, String key) {
        if (player == null || player.server == null || key == null) {
            return false;
        }
        Set<String> flags = get(player).playerFlags.get(player.getUUID());
        return flags != null && flags.contains(key);
    }

    public static void setFlag(ServerPlayer player, String key) {
        if (player == null || player.server == null || key == null) {
            return;
        }
        MoltaPlayerFlagsSavedData data = get(player);
        Set<String> flags = data.playerFlags.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
        if (flags.add(key)) {
            data.setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag players = new CompoundTag();
        for (Map.Entry<UUID, Set<String>> entry : playerFlags.entrySet()) {
            ListTag list = new ListTag();
            for (String flag : entry.getValue()) {
                list.add(StringTag.valueOf(flag));
            }
            players.put(entry.getKey().toString(), list);
        }
        tag.put("Players", players);
        return tag;
    }

    private static MoltaPlayerFlagsSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        MoltaPlayerFlagsSavedData data = new MoltaPlayerFlagsSavedData();
        CompoundTag players = tag.getCompound("Players");
        for (String uuidStr : players.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ListTag list = players.getList(uuidStr, Tag.TAG_STRING);
                Set<String> flags = new HashSet<>(list.size());
                for (int i = 0; i < list.size(); i++) {
                    flags.add(list.getString(i));
                }
                if (!flags.isEmpty()) {
                    data.playerFlags.put(uuid, flags);
                }
            } catch (IllegalArgumentException ignored) {
                // Skip malformed UUID keys.
            }
        }
        return data;
    }
}
