package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.network.ModNetworking.BuggyBoostInputPayload;
import com.kuronami.molta.network.ModNetworking.BuggyHornPayload;
import com.kuronami.molta.network.ModNetworking.BuggyToggleDrillPayload;
import com.kuronami.molta.network.ModNetworking.HoverInputPayload;
import com.kuronami.molta.network.ModNetworking.RequestGogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.SteamDashPayload;
import com.kuronami.molta.network.ModNetworking.ToggleGogglesPayload;
import com.kuronami.molta.network.MoltaNetwork;
import com.kuronami.molta.network.MoltaPacket;
import com.kuronami.molta.network.MoltaPacketHandlers;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Server-safe Fabric 1.20.1 implementation of {@link MoltaNetwork} and C2S
 * packet registration (7 C2S receivers; 5 S2C receivers and C2S sender hook
 * are installed from {@code FabricMoltaClientNetwork}).
 */
public final class FabricMoltaNetwork implements MoltaNetwork {

    public static final FabricMoltaNetwork INSTANCE = new FabricMoltaNetwork();

    public static volatile Consumer<MoltaPacket> clientSender;

    private FabricMoltaNetwork() {
    }

    public static void setClientToServerSender(Consumer<MoltaPacket> sender) {
        clientSender = sender;
    }

    /** Registers the 7 C2S server receivers on Fabric 1.20.1 channel networking. */
    public static void registerCommon() {
        ServerPlayNetworking.registerGlobalReceiver(ToggleGogglesPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    ToggleGogglesPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleToggleGoggles(player));
                });
        ServerPlayNetworking.registerGlobalReceiver(SteamDashPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    SteamDashPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleSteamDash(player));
                });
        ServerPlayNetworking.registerGlobalReceiver(HoverInputPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    HoverInputPayload payload = HoverInputPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleHoverInput(payload, player));
                });
        ServerPlayNetworking.registerGlobalReceiver(RequestGogglesTelemetryPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    RequestGogglesTelemetryPayload payload = RequestGogglesTelemetryPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleRequestGogglesTelemetry(payload, player));
                });
        ServerPlayNetworking.registerGlobalReceiver(BuggyHornPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    BuggyHornPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleBuggyHorn(player));
                });
        ServerPlayNetworking.registerGlobalReceiver(BuggyBoostInputPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    BuggyBoostInputPayload payload = BuggyBoostInputPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleBuggyBoostInput(payload, player));
                });
        ServerPlayNetworking.registerGlobalReceiver(BuggyToggleDrillPayload.TYPE.id(),
                (server, player, handler, buf, responseSender) -> {
                    BuggyToggleDrillPayload.decode(buf);
                    server.execute(() -> MoltaPacketHandlers.handleBuggyToggleDrill(player));
                });
    }

    private static FriendlyByteBuf encodePacket(MoltaPacket payload) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        payload.encode(buf);
        return buf;
    }

    @Override
    public void sendToServer(MoltaPacket payload) {
        Consumer<MoltaPacket> sender = clientSender;
        if (sender != null) {
            sender.accept(payload);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, MoltaPacket payload) {
        ServerPlayNetworking.send(player, payload.packetId(), encodePacket(payload));
    }

    @Override
    public void sendToTrackingChunk(ServerLevel level, ChunkPos chunkPos, MoltaPacket payload) {
        for (ServerPlayer player : PlayerLookup.tracking(level, chunkPos)) {
            ServerPlayNetworking.send(player, payload.packetId(), encodePacket(payload));
        }
    }

    @Override
    public void sendToPlayersNear(ServerLevel level, double x, double y, double z, double radius,
            MoltaPacket payload) {
        for (ServerPlayer player : PlayerLookup.around(level, new Vec3(x, y, z), radius)) {
            ServerPlayNetworking.send(player, payload.packetId(), encodePacket(payload));
        }
    }
}
