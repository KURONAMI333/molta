package com.kuronami.molta.fabric.client;

import com.kuronami.molta.fabric.adapter.FabricMoltaNetwork;
import com.kuronami.molta.network.CameraShakePayload;
import com.kuronami.molta.network.GrappleLinePayload;
import com.kuronami.molta.network.ModNetworking.GogglesTelemetryPayload;
import com.kuronami.molta.network.ModNetworking.SonarHighlightPayload;
import com.kuronami.molta.network.ModNetworking.TubeTransitPayload;
import com.kuronami.molta.network.MoltaPacketHandlers;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client-only Fabric networking setup: binds C2S sender and registers all 5
 * S2C payload receivers.
 */
public final class FabricMoltaClientNetwork {

    private FabricMoltaClientNetwork() {
    }

    public static void registerClient() {
        FabricMoltaNetwork.setClientToServerSender(ClientPlayNetworking::send);

        ClientPlayNetworking.registerGlobalReceiver(SonarHighlightPayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> MoltaPacketHandlers.handleSonarHighlight(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GogglesTelemetryPayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> MoltaPacketHandlers.handleGogglesTelemetry(payload)));
        ClientPlayNetworking.registerGlobalReceiver(TubeTransitPayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> MoltaPacketHandlers.handleTubeTransit(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GrappleLinePayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> MoltaPacketHandlers.handleGrappleLine(payload)));
        ClientPlayNetworking.registerGlobalReceiver(CameraShakePayload.TYPE,
                (payload, ctx) -> ctx.client().execute(() -> MoltaPacketHandlers.handleCameraShake(payload)));
    }
}
