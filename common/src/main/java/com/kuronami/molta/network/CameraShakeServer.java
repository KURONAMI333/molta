package com.kuronami.molta.network;

import com.kuronami.molta.platform.MoltaPlatform;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Server helper to broadcast distance-attenuated camera shake pulses to nearby
 * players on heavy hammer or landing shockwave impacts.
 */
public final class CameraShakeServer {

    private CameraShakeServer() {
    }

    /**
     * Sends a {@link CameraShakePayload} to every player within {@code radius}
     * blocks of {@code origin}, attenuated linearly by distance.
     */
    public static void pulse(ServerLevel level, Vec3 origin, double radius,
            float strength, int durationTicks) {
        if (level == null || origin == null || !(radius > 0.0D)
                || !Float.isFinite(strength) || strength <= 0.0F || durationTicks <= 0) {
            return;
        }
        float baseStrength = Math.max(0.0F, Math.min(1.0F, strength));
        int clampedTicks = Math.max(1, Math.min(100, durationTicks));
        double radiusSqr = radius * radius;
        for (ServerPlayer player : level.players()) {
            double distSqr = player.position().distanceToSqr(origin);
            if (distSqr > radiusSqr) {
                continue;
            }
            double dist = Math.sqrt(distSqr);
            float falloff = (float) Math.max(0.0D, 1.0D - dist / radius);
            float attenuated = baseStrength * falloff;
            if (attenuated > 0.01F) {
                MoltaPlatform.get().network().sendToPlayer(player,
                        new CameraShakePayload(attenuated, clampedTicks));
            }
        }
    }
}
