package com.kuronami.molta.fabric.adapter;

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
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Server-safe Fabric 26.3 implementation of {@link MoltaNetwork} and payload
 * registration (7 C2S + 5 S2C payloads). Client-side S2C receivers and C2S
 * sender hook are installed from {@code FabricMoltaClientNetwork}.
 */
public final class FabricMoltaNetwork implements MoltaNetwork {

    public static final FabricMoltaNetwork INSTANCE = new FabricMoltaNetwork();

    private static volatile Consumer<CustomPacketPayload> clientToServerSender;

    private FabricMoltaNetwork() {
    }

    public static void setClientToServerSender(Consumer<CustomPacketPayload> sender) {
        clientToServerSender = sender;
    }

    /** Registers all 12 payload types and the 7 C2S server receivers. */
    public static void registerCommon() {
        // S2C (5)
        PayloadTypeRegistry.clientboundPlay().register(SonarHighlightPayload.TYPE, SonarHighlightPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GogglesTelemetryPayload.TYPE, GogglesTelemetryPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TubeTransitPayload.TYPE, TubeTransitPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GrappleLinePayload.TYPE, GrappleLinePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC);

        // C2S (7)
        PayloadTypeRegistry.serverboundPlay().register(ToggleGogglesPayload.TYPE, ToggleGogglesPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SteamDashPayload.TYPE, SteamDashPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HoverInputPayload.TYPE, HoverInputPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(
                RequestGogglesTelemetryPayload.TYPE, RequestGogglesTelemetryPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BuggyHornPayload.TYPE, BuggyHornPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BuggyBoostInputPayload.TYPE, BuggyBoostInputPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BuggyToggleDrillPayload.TYPE, BuggyToggleDrillPayload.STREAM_CODEC);

        // C2S receivers (7)
        ServerPlayNetworking.registerGlobalReceiver(ToggleGogglesPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> MoltaPacketHandlers.handleToggleGoggles(ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(SteamDashPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> MoltaPacketHandlers.handleSteamDash(ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(HoverInputPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> MoltaPacketHandlers.handleHoverInput(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(RequestGogglesTelemetryPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(
                        () -> MoltaPacketHandlers.handleRequestGogglesTelemetry(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(BuggyHornPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> MoltaPacketHandlers.handleBuggyHorn(ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(BuggyBoostInputPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(
                        () -> MoltaPacketHandlers.handleBuggyBoostInput(payload, ctx.player())));
        ServerPlayNetworking.registerGlobalReceiver(BuggyToggleDrillPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> MoltaPacketHandlers.handleBuggyToggleDrill(ctx.player())));
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        Consumer<CustomPacketPayload> sender = clientToServerSender;
        if (sender != null) {
            sender.accept(payload);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload) {
        for (ServerPlayer player : PlayerLookup.tracking(level, chunkPos)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    @Override
    public void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            CustomPacketPayload payload) {
        for (ServerPlayer player : PlayerLookup.around(level, new Vec3(x, y, z), radius)) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
