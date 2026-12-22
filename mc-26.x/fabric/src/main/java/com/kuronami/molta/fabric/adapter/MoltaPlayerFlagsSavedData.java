package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.Molta;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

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

    private static final Codec<MoltaPlayerFlagsSavedData> CODEC = CompoundTag.CODEC.xmap(
            MoltaPlayerFlagsSavedData::load, MoltaPlayerFlagsSavedData::saveTag);

    private static final SavedDataType<MoltaPlayerFlagsSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Molta.MODID, "molta_player_flags"),
            MoltaPlayerFlagsSavedData::new,
            CODEC,
            null);

    private final Map<UUID, Set<String>> playerFlags = new HashMap<>();

    public MoltaPlayerFlagsSavedData() {
    }

    private static MoltaPlayerFlagsSavedData get(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public static boolean hasFlag(ServerPlayer player, String key) {
        if (player == null || player.level().getServer() == null || key == null) {
            return false;
        }
        Set<String> flags = get(player).playerFlags.get(player.getUUID());
        return flags != null && flags.contains(key);
    }

    public static void setFlag(ServerPlayer player, String key) {
        if (player == null || player.level().getServer() == null || key == null) {
            return;
        }
        MoltaPlayerFlagsSavedData data = get(player);
        Set<String> flags = data.playerFlags.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
        if (flags.add(key)) {
            data.setDirty();
        }
    }

    private CompoundTag saveTag() {
        CompoundTag tag = new CompoundTag();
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

    private static MoltaPlayerFlagsSavedData load(CompoundTag tag) {
        MoltaPlayerFlagsSavedData data = new MoltaPlayerFlagsSavedData();
        CompoundTag players = tag.getCompoundOrEmpty("Players");
        for (String uuidStr : players.keySet()) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ListTag list = players.getList(uuidStr).orElseGet(ListTag::new);
                Set<String> flags = new HashSet<>(list.size());
                for (int i = 0; i < list.size(); i++) {
                    list.getString(i).ifPresent(flags::add);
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
