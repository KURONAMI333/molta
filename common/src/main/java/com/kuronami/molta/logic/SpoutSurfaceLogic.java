package com.kuronami.molta.logic;

/**
 * Pure geometry for matching the molten spout's falling stream and splash
 * particles to the actual surface inside the receiver block. All surface
 * heights are block-relative (0.0..1.0).
 */
public final class SpoutSurfaceLogic {

    public static final float FALLBACK_SURFACE_Y = 0.75f;
    public static final float MIN_SURFACE_Y = 0.05f;

    private SpoutSurfaceLogic() {
    }

    public static float troughSurfaceY(int amountMb, int capacityMb) {
        float ratio = ratio(amountMb, capacityMb);
        return (2.8f + ratio * (7.2f - 2.8f)) / 16.0f;
    }

    public static float castingStamperSurfaceY(int deltaYFromController) {
        return clampSurface(10.5f / 16.0f - deltaYFromController);
    }

    public static float alloyMixerSurfaceY(int deltaYFromController) {
        return clampSurface(29.6f / 16.0f - deltaYFromController);
    }

    public static float largeBronzeTankSurfaceY(int amountMb, int capacityMb, int deltaYFromController) {
        float ratio = ratio(amountMb, capacityMb);
        float local = (9.05f + ratio * (37.95f - 9.05f)) / 16.0f;
        return clampSurface(local - deltaYFromController);
    }

    public static float chainedSpoutSurfaceY() {
        return 10.0f / 16.0f;
    }

    public static float fallbackSurfaceY(double shapeMaxY) {
        if (shapeMaxY > 0.05 && shapeMaxY <= 1.0) {
            return (float) shapeMaxY;
        }
        return FALLBACK_SURFACE_Y;
    }

    public static float streamBottomY(int pourDistance, float targetSurfaceY) {
        return (targetSurfaceY - 0.02f) - Math.max(1, pourDistance);
    }

    public static float splashWorldY(int targetBlockY, float targetSurfaceY) {
        return targetBlockY + targetSurfaceY + 0.04f;
    }

    private static float ratio(int amountMb, int capacityMb) {
        if (capacityMb <= 0 || amountMb <= 0) {
            return 0.0f;
        }
        float ratio = (float) amountMb / (float) capacityMb;
        return Math.max(0.0f, Math.min(1.0f, ratio));
    }

    private static float clampSurface(float y) {
        if (Float.isNaN(y)) {
            return MIN_SURFACE_Y;
        }
        return Math.max(MIN_SURFACE_Y, Math.min(1.0f, y));
    }
}
