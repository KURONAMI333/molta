package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C notification of a fired steam grapple line so nearby clients render the
 * brass-and-cast-iron chain and anchor hook between shooter and impact point.
 */
public record GrappleLinePayload(
        int playerEntityId,
        double startX,
        double startY,
        double startZ,
        double targetX,
        double targetY,
        double targetZ,
        boolean highPressure,
        int durationTicks) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<GrappleLinePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "grapple_line"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GrappleLinePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeVarInt(payload.playerEntityId());
                        buf.writeDouble(payload.startX());
                        buf.writeDouble(payload.startY());
                        buf.writeDouble(payload.startZ());
                        buf.writeDouble(payload.targetX());
                        buf.writeDouble(payload.targetY());
                        buf.writeDouble(payload.targetZ());
                        buf.writeBoolean(payload.highPressure());
                        buf.writeVarInt(payload.durationTicks());
                    },
                    buf -> new GrappleLinePayload(
                            buf.readVarInt(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readDouble(),
                            buf.readBoolean(),
                            buf.readVarInt()));

    public GrappleLinePayload {
        startX = finiteOrZero(startX);
        startY = finiteOrZero(startY);
        startZ = finiteOrZero(startZ);
        targetX = finiteOrZero(targetX);
        targetY = finiteOrZero(targetY);
        targetZ = finiteOrZero(targetZ);
        durationTicks = Math.max(1, Math.min(200, durationTicks));
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
