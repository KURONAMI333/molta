package com.kuronami.molta.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/**
 * Loader-neutral packet dispatch boundary. Concrete implementations wrap
 * NeoForge's {@code PacketDistributor} or Fabric's {@code ServerPlayNetworking}
 * / {@code ClientPlayNetworking}.
 */
public interface MoltaNetwork {

    void sendToServer(CustomPacketPayload payload);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload);

    void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            CustomPacketPayload payload);
}
