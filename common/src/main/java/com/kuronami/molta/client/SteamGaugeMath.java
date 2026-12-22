package com.kuronami.molta.client;

import com.kuronami.molta.logic.SteamPressureLogic;

/**
 * Pure needle math for the mini analog pressure gauge (no Minecraft types).
 * The dial spans {@code 0..MAX_BAR} BAR mapped to {@code -135..+135} degrees,
 * where 0 degrees points straight up; negative angles lean left.
 */
public final class SteamGaugeMath {

    public static final double MAX_BAR = SteamPressureLogic.MAX_BAR;
    public static final double MIN_ANGLE_DEG = -135.0;
    public static final double MAX_ANGLE_DEG = 135.0;
    public static final double SWEEP_DEG = MAX_ANGLE_DEG - MIN_ANGLE_DEG;

    private SteamGaugeMath() {
    }

    /** Normalizes a BAR reading to {@code 0..1}, clamping out-of-range and NaN input. */
    public static double normalized(double bar) {
        if (Double.isNaN(bar) || bar <= 0.0) {
            return 0.0;
        }
        if (bar >= MAX_BAR) {
            return 1.0;
        }
        return bar / MAX_BAR;
    }

    /** Needle angle in degrees from straight up for a BAR reading. */
    public static double needleAngleDeg(double bar) {
        return MIN_ANGLE_DEG + normalized(bar) * SWEEP_DEG;
    }

    /** Horizontal direction component for an angle from straight up (clockwise positive). */
    public static double dx(double angleDeg) {
        return Math.sin(Math.toRadians(angleDeg));
    }

    /** Vertical direction component for an angle from straight up (up is negative). */
    public static double dy(double angleDeg) {
        return -Math.cos(Math.toRadians(angleDeg));
    }
}
