package com.kuronami.molta.network;

import com.kuronami.molta.Molta;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C camera impact shake pulse with normalized strength {@code [0, 1]} and
 * decay duration in ticks.
 */
public record CameraShakePayload(float strength, int durationTicks) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CameraShakePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "camera_shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CameraShakePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeFloat(payload.strength());
                        buf.writeVarInt(payload.durationTicks());
                    },
                    buf -> new CameraShakePayload(buf.readFloat(), buf.readVarInt()));

    public CameraShakePayload {
        strength = Float.isFinite(strength) ? Math.max(0.0F, Math.min(1.0F, strength)) : 0.0F;
        durationTicks = Math.max(1, Math.min(100, durationTicks));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
