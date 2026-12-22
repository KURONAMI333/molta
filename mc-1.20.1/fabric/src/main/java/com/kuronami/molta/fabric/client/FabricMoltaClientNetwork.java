package com.kuronami.molta.fabric.client;

import com.kuronami.molta.fabric.adapter.FabricMoltaNetwork;
import com.kuronami.molta.network.CameraShakePayload;
import com.kuronami.molta.network.GrappleLinePayload;
import com.kuronami.molta.network.ModNetworking.GogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.SonarHighlightPayload;
import com.kuronami.molta.network.ModNetworking.TubeTransitPayload;
import com.kuronami.molta.network.MoltaPacketHandlers;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Client-only Fabric 1.20.1 networking setup: binds C2S sender and registers
 * all 5 S2C packet receivers over Fabric channel networking.
 */
public final class FabricMoltaClientNetwork {

    private FabricMoltaClientNetwork() {
    }

    public static void registerClient() {
        FabricMoltaNetwork.setClientToServerSender(packet -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            packet.encode(buf);
            ClientPlayNetworking.send(packet.packetId(), buf);
        });

        ClientPlayNetworking.registerGlobalReceiver(SonarHighlightPayload.TYPE.id(),
                (client, handler, buf, responseSender) -> {
                    SonarHighlightPayload payload = SonarHighlightPayload.decode(buf);
                    client.execute(() -> MoltaPacketHandlers.handleSonarHighlight(payload));
                });
        ClientPlayNetworking.registerGlobalReceiver(GogglesTelemetryPayload.TYPE.id(),
                (client, handler, buf, responseSender) -> {
                    GogglesTelemetryPayload payload = GogglesTelemetryPayload.decode(buf);
                    client.execute(() -> MoltaPacketHandlers.handleGogglesTelemetry(payload));
                });
        ClientPlayNetworking.registerGlobalReceiver(TubeTransitPayload.TYPE.id(),
                (client, handler, buf, responseSender) -> {
                    TubeTransitPayload payload = TubeTransitPayload.decode(buf);
                    client.execute(() -> MoltaPacketHandlers.handleTubeTransit(payload));
                });
        ClientPlayNetworking.registerGlobalReceiver(GrappleLinePayload.TYPE.id(),
                (client, handler, buf, responseSender) -> {
                    GrappleLinePayload payload = GrappleLinePayload.decode(buf);
                    client.execute(() -> MoltaPacketHandlers.handleGrappleLine(payload));
                });
        ClientPlayNetworking.registerGlobalReceiver(CameraShakePayload.TYPE.id(),
                (client, handler, buf, responseSender) -> {
                    CameraShakePayload payload = CameraShakePayload.decode(buf);
                    client.execute(() -> MoltaPacketHandlers.handleCameraShake(payload));
                });
    }
}
