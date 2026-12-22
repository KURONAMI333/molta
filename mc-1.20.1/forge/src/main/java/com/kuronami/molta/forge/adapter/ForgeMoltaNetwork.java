package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.network.CameraShakePayload;
import com.kuronami.molta.network.GrappleLinePayload;
import com.kuronami.molta.network.ModNetworking.BuggyBoostInputPayload;
import com.kuronami.molta.network.ModNetworking.BuggyHornPayload;
import com.kuronami.molta.network.ModNetworking.BuggyToggleDrillPayload;
import com.kuronami.molta.network.ModNetworking.GogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.HoverInputPayload;
import com.kuronami.molta.network.ModNetworking.RequestGogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.SonarHighlightPayload;
import com.kuronami.molta.network.ModNetworking.SteamDashPayload;
import com.kuronami.molta.network.ModNetworking.ToggleGogglesPayload;
import com.kuronami.molta.network.ModNetworking.TubeTransitPayload;
import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.network.MoltaPacket;
import com.kuronami.molta.network.MoltaPacketHandlers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Forge 1.20.1 implementation of {@link MoltaNetwork} backed by a
 * {@link SimpleChannel}.
 */
public final class ForgeMoltaNetwork implements MoltaNetwork {

    public static final ForgeMoltaNetwork INSTANCE = new ForgeMoltaNetwork();

    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel channel;

    private ForgeMoltaNetwork() {
    }

    public static synchronized void registerPayloads() {
        if (channel != null) {
            return;
        }
        SimpleChannel ch = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(Molta.MODID, "main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals);

        ch.messageBuilder(SonarHighlightPayload.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SonarHighlightPayload::encode)
                .decoder(SonarHighlightPayload::decode)
                .consumerMainThread((payload, ctx) ->
                        MoltaPacketHandlers.handleSonarHighlight(payload))
                .add();
        ch.messageBuilder(ToggleGogglesPayload.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleGogglesPayload::encode)
                .decoder(ToggleGogglesPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleToggleGoggles(sender);
                    }
                })
                .add();
        ch.messageBuilder(SteamDashPayload.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SteamDashPayload::encode)
                .decoder(SteamDashPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleSteamDash(sender);
                    }
                })
                .add();
        ch.messageBuilder(HoverInputPayload.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(HoverInputPayload::encode)
                .decoder(HoverInputPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleHoverInput(payload, sender);
                    }
                })
                .add();
        ch.messageBuilder(GogglesTelemetryPayload.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GogglesTelemetryPayload::encode)
                .decoder(GogglesTelemetryPayload::decode)
                .consumerMainThread((payload, ctx) ->
                        MoltaPacketHandlers.handleGogglesTelemetry(payload))
                .add();
        ch.messageBuilder(RequestGogglesTelemetryPayload.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RequestGogglesTelemetryPayload::encode)
                .decoder(RequestGogglesTelemetryPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleRequestGogglesTelemetry(payload, sender);
                    }
                })
                .add();
        ch.messageBuilder(BuggyHornPayload.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuggyHornPayload::encode)
                .decoder(BuggyHornPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleBuggyHorn(sender);
                    }
                })
                .add();
        ch.messageBuilder(BuggyBoostInputPayload.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuggyBoostInputPayload::encode)
                .decoder(BuggyBoostInputPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleBuggyBoostInput(payload, sender);
                    }
                })
                .add();
        ch.messageBuilder(BuggyToggleDrillPayload.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuggyToggleDrillPayload::encode)
                .decoder(BuggyToggleDrillPayload::decode)
                .consumerMainThread((payload, ctx) -> {
                    ServerPlayer sender = ctx.get().getSender();
                    if (sender != null) {
                        MoltaPacketHandlers.handleBuggyToggleDrill(sender);
                    }
                })
                .add();
        ch.messageBuilder(TubeTransitPayload.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TubeTransitPayload::encode)
                .decoder(TubeTransitPayload::decode)
                .consumerMainThread((payload, ctx) ->
                        MoltaPacketHandlers.handleTubeTransit(payload))
                .add();
        ch.messageBuilder(GrappleLinePayload.class, 10, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GrappleLinePayload::encode)
                .decoder(GrappleLinePayload::decode)
                .consumerMainThread((payload, ctx) ->
                        MoltaPacketHandlers.handleGrappleLine(payload))
                .add();
        ch.messageBuilder(CameraShakePayload.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CameraShakePayload::encode)
                .decoder(CameraShakePayload::decode)
                .consumerMainThread((payload, ctx) ->
                        MoltaPacketHandlers.handleCameraShake(payload))
                .add();

        channel = ch;
    }

    private static SimpleChannel requireChannel() {
        SimpleChannel ch = channel;
        if (ch == null) {
            throw new IllegalStateException("Molta network channel not registered");
        }
        return ch;
    }

    @Override
    public void sendToServer(MoltaPacket payload) {
        requireChannel().sendToServer(payload);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, MoltaPacket payload) {
        requireChannel().send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    @Override
    public void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, MoltaPacket payload) {
        requireChannel().send(
                PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunk(chunkPos.x, chunkPos.z)),
                payload);
    }

    @Override
    public void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            MoltaPacket payload) {
        requireChannel().send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        x, y, z, radius, level.dimension())),
                payload);
    }
}
