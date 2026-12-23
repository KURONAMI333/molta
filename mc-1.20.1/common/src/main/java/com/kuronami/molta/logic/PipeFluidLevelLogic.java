package com.kuronami.molta.logic;

/**
 * Pure rules for the visible fluid level inside a windowed pipe. Gases fill
 * the window, liquids track the pool share between an 8% floor and the full
 * window, and client-side display smoothly follows the target share.
 */
public final class PipeFluidLevelLogic {

    public static final float MIN_LIQUID_FRACTION = 0.08f;
    public static final float SMOOTH_RATE = 0.28f;
    public static final float SNAP_EPSILON = 0.002f;

    private PipeFluidLevelLogic() {
    }

    public static float fillFraction(int amountMb, int capacityMb, boolean isGas) {
        if (amountMb <= 0) {
            return 0.0f;
        }
        if (isGas) {
            return 1.0f;
        }
        int capacity = Math.max(1, capacityMb);
        float fraction = (float) amountMb / capacity;
        return Math.max(MIN_LIQUID_FRACTION, Math.min(1.0f, fraction));
    }

    public static float smoothStep(float displayed, float target, float dtTicks) {
        if (dtTicks <= 0.0f || Float.isNaN(dtTicks)) {
            return displayed;
        }
        double alpha = 1.0 - Math.exp(-SMOOTH_RATE * dtTicks);
        float next = (float) (displayed + (target - displayed) * alpha);
        if (Math.abs(target - next) < SNAP_EPSILON) {
            return target;
        }
        return next;
    }

    public static float topY(float minY, float maxY, float fraction) {
        float clamped = Float.isNaN(fraction) ? 0.0f : Math.max(0.0f, Math.min(1.0f, fraction));
        return minY + (maxY - minY) * clamped;
    }
}
