package com.kuronami.molta.network;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/**
 * Loader-neutral packet dispatch boundary. Concrete implementations wrap
 * Forge's {@code SimpleChannel} or Fabric's {@code ServerPlayNetworking}
 * / {@code ClientPlayNetworking}.
 */
public interface MoltaNetwork {

    void sendToServer(MoltaPacket payload);

    void sendToPlayer(ServerPlayer player, MoltaPacket payload);

    void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, MoltaPacket payload);

    void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            MoltaPacket payload);
}
