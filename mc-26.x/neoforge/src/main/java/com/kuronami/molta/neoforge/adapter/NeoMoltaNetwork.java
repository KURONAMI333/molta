package com.kuronami.molta.neoforge.adapter;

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
import com.kuronami.molta.network.MoltaPacketHandlers;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * NeoForge 1.21.1 implementation of {@link MoltaNetwork} and payload registrar.
 */
public final class NeoMoltaNetwork implements MoltaNetwork {

    public static final NeoMoltaNetwork INSTANCE = new NeoMoltaNetwork();

    private NeoMoltaNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Molta.MODID);
        registrar.playToClient(SonarHighlightPayload.TYPE, SonarHighlightPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> MoltaPacketHandlers.handleSonarHighlight(payload)));
        registrar.playToServer(ToggleGogglesPayload.TYPE, ToggleGogglesPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleToggleGoggles(player));
                    }
                });
        registrar.playToServer(SteamDashPayload.TYPE, SteamDashPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleSteamDash(player));
                    }
                });
        registrar.playToServer(HoverInputPayload.TYPE, HoverInputPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleHoverInput(payload, player));
                    }
                });
        registrar.playToClient(GogglesTelemetryPayload.TYPE, GogglesTelemetryPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> MoltaPacketHandlers.handleGogglesTelemetry(payload)));
        registrar.playToServer(RequestGogglesTelemetryPayload.TYPE, RequestGogglesTelemetryPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleRequestGogglesTelemetry(payload, player));
                    }
                });
        registrar.playToServer(BuggyHornPayload.TYPE, BuggyHornPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleBuggyHorn(player));
                    }
                });
        registrar.playToServer(BuggyBoostInputPayload.TYPE, BuggyBoostInputPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleBuggyBoostInput(payload, player));
                    }
                });
        registrar.playToServer(BuggyToggleDrillPayload.TYPE, BuggyToggleDrillPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        ctx.enqueueWork(() -> MoltaPacketHandlers.handleBuggyToggleDrill(player));
                    }
                });
        registrar.playToClient(TubeTransitPayload.TYPE, TubeTransitPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> MoltaPacketHandlers.handleTubeTransit(payload)));
        registrar.playToClient(GrappleLinePayload.TYPE, GrappleLinePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> MoltaPacketHandlers.handleGrappleLine(payload)));
        registrar.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> MoltaPacketHandlers.handleCameraShake(payload)));
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientSender.send(payload);
    }

    /** Client-only holder so a dedicated server never loads the client distributor. */
    private static final class ClientSender {
        private ClientSender() {
        }

        static void send(CustomPacketPayload payload) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingChunk(level, chunkPos, payload);
    }

    @Override
    public void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, radius, payload);
    }
}
