package com.kuronami.molta.logic;

/**
 * Pure Java logic for the Steam Digester (no Minecraft types):
 * pressure gate evaluation, blowdown steam drain calculation, gauge needle
 * angle math, and overpressure relief cadence.
 */
public final class SteamDigesterLogic {

    public static final double GAUGE_MIN_ANGLE_DEG = -135.0;
    public static final double GAUGE_MAX_ANGLE_DEG = 135.0;
    public static final double GAUGE_SWEEP_DEG = GAUGE_MAX_ANGLE_DEG - GAUGE_MIN_ANGLE_DEG;
    public static final int RELIEF_HISS_INTERVAL_TICKS = 25;

    private SteamDigesterLogic() {
    }

    /** Evaluates live BAR pressure against a recipe's {@code minBar}/{@code maxBar} window. */
    public static SteamPressureLogic.PressureGate evaluatePressureGate(
            double currentBar, float minBar, float maxBar) {
        return SteamPressureLogic.evaluateRecipePressure(currentBar, minBar, maxBar);
    }

    /** Returns true only when live BAR pressure satisfies the recipe's window. */
    public static boolean canProcess(double currentBar, float minBar, float maxBar) {
        return evaluatePressureGate(currentBar, minBar, maxBar) == SteamPressureLogic.PressureGate.OK;
    }

    /**
     * Computes the single-shot blowdown steam drain in mB at cycle completion,
     * clamped to {@code [0, storedSteamMb]}.
     */
    public static int computeBlowdownDrain(int storedSteamMb, int blowdownMb) {
        if (storedSteamMb <= 0 || blowdownMb <= 0) {
            return 0;
        }
        return Math.min(storedSteamMb, blowdownMb);
    }

    /**
     * Computes the dial needle angle in radians for {@code bar} over {@code [0, maxBar]},
     * spanning {@code -135 deg .. +135 deg} around straight up.
     */
    public static double needleAngleRad(double bar, double maxBar) {
        double normalized;
        if (Double.isNaN(bar) || Double.isNaN(maxBar) || maxBar <= 0.0 || bar <= 0.0) {
            normalized = 0.0;
        } else if (bar >= maxBar) {
            normalized = 1.0;
        } else {
            normalized = bar / maxBar;
        }
        double deg = GAUGE_MIN_ANGLE_DEG + normalized * GAUGE_SWEEP_DEG;
        return Math.toRadians(deg);
    }

    /** Returns true when a high-pressure pause should emit a relief hiss and wisp burst. */
    public static boolean shouldTriggerReliefHiss(SteamPressureLogic.PressureGate gate, int tickCount) {
        return gate == SteamPressureLogic.PressureGate.TOO_HIGH
                && tickCount > 0
                && tickCount % RELIEF_HISS_INTERVAL_TICKS == 0;
    }
}
