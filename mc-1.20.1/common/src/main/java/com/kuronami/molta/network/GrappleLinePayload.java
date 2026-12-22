package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import net.minecraft.network.FriendlyByteBuf;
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
        int durationTicks) implements MoltaPacket {

    public static final MoltaPacket.Type TYPE =
            new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "grapple_line"));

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
    public ResourceLocation packetId() {
        return TYPE.id();
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(playerEntityId);
        buf.writeDouble(startX);
        buf.writeDouble(startY);
        buf.writeDouble(startZ);
        buf.writeDouble(targetX);
        buf.writeDouble(targetY);
        buf.writeDouble(targetZ);
        buf.writeBoolean(highPressure);
        buf.writeVarInt(durationTicks);
    }

    public static GrappleLinePayload decode(FriendlyByteBuf buf) {
        return new GrappleLinePayload(
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean(),
                buf.readVarInt());
    }
}
