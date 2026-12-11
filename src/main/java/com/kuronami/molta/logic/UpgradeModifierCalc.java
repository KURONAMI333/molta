package com.kuronami.molta.logic;

/**
 * Speed / steam-cost modifiers from external parts (bellows, auxiliary burner,
 * cooling jacket) and GUI modules (pure Java, no Minecraft types).
 *
 * <p>Formulas are fixed by the design plan: bellows and overpressure raise
 * both speed and per-tick steam draw proportionally, so steam per item stays
 * neutral unless an efficiency module is fitted. The guaranteed floor is
 * steam per item >= 0.60 x base for every combination (see tests).
 */
public final class UpgradeModifierCalc {

    /** Speed multiplier per facing copper bellows (max 2 counted). */
    public static final double BELLOWS_SPEED_PER_UNIT = 0.40;

    /** Speed multiplier from one overpressure core module. */
    public static final double OVERPRESSURE_SPEED = 0.80;

    /** Extra speed while an auxiliary burner burns solid fuel (costs fuel, not steam). */
    public static final double AUX_BURNER_SPEED = 0.35;

    /** Steam-saver valve module: steam draw x 0.80. */
    public static final double STEAM_SAVER_MULT = 0.80;

    /** Cooling jacket active on an overpressure machine: steam draw x 0.85. */
    public static final double COOLING_MULT = 0.85;

    /** Steam multiplier step per parallel chamber module (max 3 stacked in one slot). */
    public static final double PARALLEL_STEAM_PER_UNIT = 0.85;

    public static final int MAX_BELLOWS = 2;
    public static final int MAX_PARALLEL = 3;
    public static final int MIN_EFFECTIVE_TICKS = 4;

    private UpgradeModifierCalc() {
    }

    public static int clampBellows(int bellowsCount) {
        return Math.max(0, Math.min(MAX_BELLOWS, bellowsCount));
    }

    public static int clampParallel(int parallelCount) {
        return Math.max(0, Math.min(MAX_PARALLEL, parallelCount));
    }

    /** Steam-speed multiplier: bellows and overpressure also raise per-tick steam draw. */
    public static double steamSpeedMult(int bellowsCount, boolean hasOverpressure) {
        return 1.0 + clampBellows(bellowsCount) * BELLOWS_SPEED_PER_UNIT
                + (hasOverpressure ? OVERPRESSURE_SPEED : 0.0);
    }

    /** Total speed multiplier including the auxiliary burner. */
    public static double totalSpeedMult(int bellowsCount, boolean hasOverpressure, boolean auxBurnerLit) {
        return steamSpeedMult(bellowsCount, hasOverpressure)
                + (auxBurnerLit ? AUX_BURNER_SPEED : 0.0);
    }

    /** Processing time in ticks after speed modifiers, floored at 4 ticks. */
    public static int effectiveTicks(int baseTicks, double totalSpeedMult) {
        return Math.max(MIN_EFFECTIVE_TICKS, (int) Math.round(baseTicks / totalSpeedMult));
    }

    /** Efficiency multiplier applied to per-tick steam draw. */
    public static double effMult(boolean hasSteamSaver, boolean hasOverpressure, boolean coolingJacketActive) {
        return (hasSteamSaver ? STEAM_SAVER_MULT : 1.0)
                * (hasOverpressure && coolingJacketActive ? COOLING_MULT : 1.0);
    }

    /** Parallel steam multiplier (batch size is 1 + parallel count). */
    public static double parallelSteamMult(int parallelCount) {
        return 1.0 + clampParallel(parallelCount) * PARALLEL_STEAM_PER_UNIT;
    }

    /** Items processed at once. */
    public static int batchSize(int parallelCount) {
        return 1 + clampParallel(parallelCount);
    }

    /**
     * Effective steam draw per tick (minimum 1 mB/t). The auxiliary burner
     * does not add steam draw; it burns its own solid fuel.
     */
    public static int effectiveSteamPerTick(int baseSteamPerTick, int bellowsCount,
            boolean hasOverpressure, boolean hasSteamSaver, boolean coolingJacketActive,
            int parallelCount) {
        double steamSpeed = steamSpeedMult(bellowsCount, hasOverpressure);
        double eff = effMult(hasSteamSaver, hasOverpressure, coolingJacketActive);
        double parallel = parallelSteamMult(parallelCount);
        return Math.max(1, (int) Math.round(baseSteamPerTick * steamSpeed * eff * parallel));
    }

    /** Total steam consumed by one item at the given modifiers. */
    public static int steamPerItem(int baseSteamPerTick, int baseTicks, int bellowsCount,
            boolean hasOverpressure, boolean hasSteamSaver, boolean coolingJacketActive,
            boolean auxBurnerLit, int parallelCount) {
        int ticks = effectiveTicks(baseTicks,
                totalSpeedMult(bellowsCount, hasOverpressure, auxBurnerLit));
        int perTick = effectiveSteamPerTick(baseSteamPerTick, bellowsCount, hasOverpressure,
                hasSteamSaver, coolingJacketActive, parallelCount);
        return perTick * ticks;
    }
}
