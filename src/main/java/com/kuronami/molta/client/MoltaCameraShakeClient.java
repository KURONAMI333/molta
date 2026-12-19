package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.lang.ref.WeakReference;

/**
 * Subtle damped impact trauma for Molta heavy impacts (pile hammer shockwave,
 * overpressure boots landing). Bounded within +/-2.2 deg pitch/yaw and
 * +/-1.4 deg roll so it delivers crisp tactile punch without camera nausea.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class MoltaCameraShakeClient {

    private static final float MAX_PITCH_YAW_DEG = 2.2F;
    private static final float MAX_ROLL_DEG = 1.4F;

    private static float trauma;
    private static float decayPerTick;
    private static double phaseSeed;
    private static WeakReference<ClientLevel> lastLevel;

    private MoltaCameraShakeClient() {
    }

    /** Queues or reinforces a camera shake pulse (called on the client main thread). */
    public static void accept(float strength, int durationTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        lastLevel = new WeakReference<>(minecraft.level);
        float clamped = Float.isFinite(strength) ? Math.max(0.0F, Math.min(1.0F, strength)) : 0.0F;
        if (clamped <= 0.001F) {
            return;
        }
        int ticks = Math.max(1, Math.min(100, durationTicks));
        float nextTrauma = Math.max(trauma, clamped);
        float nextDecay = nextTrauma / (float) ticks;
        if (nextTrauma > trauma) {
            decayPerTick = nextDecay;
        } else {
            decayPerTick = decayPerTick > 0.0F ? Math.min(decayPerTick, nextDecay) : nextDecay;
        }
        trauma = nextTrauma;
        phaseSeed = (phaseSeed + 1.37D) % 100.0D;
    }

    /** Resets shake state cleanly. */
    public static void reset() {
        trauma = 0.0F;
        decayPerTick = 0.0F;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        lastLevel = null;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || lastLevel == null || lastLevel.get() != level) {
            reset();
            lastLevel = level == null ? null : new WeakReference<>(level);
            return;
        }
        if (minecraft.isPaused() || trauma <= 0.0F) {
            return;
        }
        trauma = Math.max(0.0F, trauma - Math.max(0.005F, decayPerTick));
        if (trauma <= 0.001F) {
            reset();
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || lastLevel == null || lastLevel.get() != level) {
            reset();
            return;
        }
        if (minecraft.isPaused() || trauma <= 0.001F) {
            return;
        }
        float pt = (float) event.getPartialTick();
        float current = Math.max(0.0F, trauma - decayPerTick * pt);
        if (current <= 0.001F) {
            return;
        }
        float weight = (float) Math.pow(current, 1.5D);
        double t = (level.getGameTime() + pt) * 1.9D + phaseSeed;

        float pitchOffset = (float) (Math.sin(t * 2.7D) * 0.7D + Math.cos(t * 4.3D) * 0.3D)
                * MAX_PITCH_YAW_DEG * weight;
        float yawOffset = (float) (Math.sin(t * 2.3D + 1.1D) * 0.7D + Math.cos(t * 3.9D + 0.5D) * 0.3D)
                * MAX_PITCH_YAW_DEG * weight;
        float rollOffset = (float) (Math.sin(t * 3.1D + 2.2D) * 0.75D + Math.cos(t * 5.1D) * 0.25D)
                * MAX_ROLL_DEG * weight;

        event.setPitch(Mth.clamp(event.getPitch() + pitchOffset, -90.0F, 90.0F));
        event.setYaw(event.getYaw() + yawOffset);
        event.setRoll(event.getRoll() + rollOffset);
    }
}
