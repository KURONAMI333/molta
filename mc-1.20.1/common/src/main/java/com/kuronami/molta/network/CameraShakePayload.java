package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C camera impact shake pulse with normalized strength {@code [0, 1]} and
 * decay duration in ticks.
 */
public record CameraShakePayload(float strength, int durationTicks) implements MoltaPacket {

    public static final MoltaPacket.Type TYPE =
            new MoltaPacket.Type(new ResourceLocation(Molta.MODID, "camera_shake"));

    public CameraShakePayload {
        strength = Float.isFinite(strength) ? Math.max(0.0F, Math.min(1.0F, strength)) : 0.0F;
        durationTicks = Math.max(1, Math.min(100, durationTicks));
    }

    @Override
    public ResourceLocation packetId() {
        return TYPE.id();
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeFloat(strength);
        buf.writeVarInt(durationTicks);
    }

    public static CameraShakePayload decode(FriendlyByteBuf buf) {
        return new CameraShakePayload(buf.readFloat(), buf.readVarInt());
    }
}
