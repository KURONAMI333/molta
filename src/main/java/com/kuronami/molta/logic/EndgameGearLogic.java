package com.kuronami.molta.logic;

/**
 * Beta 0.9 endgame reward balance rules (pure Java, no Minecraft types):
 * the overpressure power armor, the steam pile hammer, the high-pressure
 * grapple Mk.II and the core automaton upgrade.
 */
public final class EndgameGearLogic {

    // -- overpressure power armor -------------------------------------------

    /** Steam the overpressure chestplate holds, in mB. */
    public static final int OVERPRESSURE_CHEST_CAPACITY_MB = 64_000;
    /** Steam dash distance of the overpressure leggings, in blocks. */
    public static final double OVERPRESSURE_DASH_DISTANCE = 10.0;
    /** Overpressure dash cooldown, in ticks (2 s). */
    public static final int OVERPRESSURE_DASH_COOLDOWN_TICKS = 40;
    /** Steam one overpressure dash costs, in mB. */
    public static final int OVERPRESSURE_DASH_STEAM_COST_MB = 120;
    /** Minimum fall height for the boots' landing shockwave, in blocks. */
    public static final float SHOCKWAVE_MIN_FALL_HEIGHT = 5.0F;
    /** Fall height at which the landing shockwave reaches its maximum, in blocks. */
    public static final float SHOCKWAVE_FULL_FALL_HEIGHT = 20.0F;
    /** Landing shockwave radius, in blocks. */
    public static final double SHOCKWAVE_RADIUS = 4.5;
    /** Landing shockwave damage at the minimum fall height. */
    public static final float SHOCKWAVE_MIN_DAMAGE = 8.0F;
    /** Landing shockwave damage at (and above) the full fall height. */
    public static final float SHOCKWAVE_MAX_DAMAGE = 16.0F;
    /** Steam one landing shockwave costs, in mB. */
    public static final int SHOCKWAVE_STEAM_COST_MB = 200;

    // -- steam pile hammer ---------------------------------------------------

    /** Melee attack damage of the steam pile hammer. */
    public static final float PILE_HAMMER_ATTACK_DAMAGE = 11.0F;
    /** Forward reach of the charged pile shockwave, in blocks. */
    public static final double PILE_HAMMER_WAVE_RANGE = 4.5;
    /** Damage of the charged pile shockwave. */
    public static final float PILE_HAMMER_WAVE_DAMAGE = 15.0F;
    /** Steam one pile shockwave costs, in mB. */
    public static final int PILE_HAMMER_WAVE_STEAM_COST_MB = 300;
    /** Pile shockwave cooldown, in ticks (2.5 s). */
    public static final int PILE_HAMMER_WAVE_COOLDOWN_TICKS = 50;
    /** Minimum right-click charge before the pile shockwave can fire, in ticks. */
    public static final int PILE_HAMMER_MIN_CHARGE_TICKS = 10;

    // -- high-pressure grapple Mk.II ----------------------------------------

    /** Grapple Mk.II reach, in blocks. */
    public static final double HIGH_PRESSURE_GRAPPLE_RANGE = 48.0;
    /** Reel-in speed multiplier over the base grapple. */
    public static final double HIGH_PRESSURE_GRAPPLE_REEL_MULT = 1.8;
    /** Air recasts allowed before landing (2 recasts = 3 total leaps). */
    public static final int HIGH_PRESSURE_GRAPPLE_MAX_AIR_RECASTS = 2;
    /** Steam one grapple Mk.II shot costs, in mB. */
    public static final int HIGH_PRESSURE_GRAPPLE_STEAM_COST_MB = 120;

    // -- core automaton upgrade ---------------------------------------------

    /** Internal steam capacity of a core-upgraded automaton, in mB. */
    public static final int CORE_AUTOMATON_CAPACITY_MB = 12_000;
    /** Movement speed multiplier of a core-upgraded automaton. */
    public static final double CORE_AUTOMATON_SPEED_MULT = 1.45;
    /** Work speed multiplier (goal intervals) of a core-upgraded automaton. */
    public static final double CORE_AUTOMATON_WORK_SPEED_MULT = 2.0;

    private EndgameGearLogic() {
    }

    /**
     * Landing shockwave damage for a fall of {@code fallDistance} blocks:
     * zero below {@link #SHOCKWAVE_MIN_FALL_HEIGHT}, then a smooth ramp from
     * {@link #SHOCKWAVE_MIN_DAMAGE} to {@link #SHOCKWAVE_MAX_DAMAGE} that is
     * clamped at the full height.
     */
    public static float computeLandingShockwaveDamage(float fallDistance) {
        if (!(fallDistance >= SHOCKWAVE_MIN_FALL_HEIGHT)) {
            return 0.0F;
        }
        float span = SHOCKWAVE_FULL_FALL_HEIGHT - SHOCKWAVE_MIN_FALL_HEIGHT;
        float progress = Math.min(1.0F, (fallDistance - SHOCKWAVE_MIN_FALL_HEIGHT) / span);
        return SHOCKWAVE_MIN_DAMAGE + (SHOCKWAVE_MAX_DAMAGE - SHOCKWAVE_MIN_DAMAGE) * progress;
    }

    /** True when the grapple may fire: on the ground or with recasts left. */
    public static boolean canAirRecast(boolean onGround, int airRecastsUsed) {
        return onGround || airRecastsUsed < HIGH_PRESSURE_GRAPPLE_MAX_AIR_RECASTS;
    }

    /** Recast counter after a shot: landing resets it, an air shot counts one. */
    public static int nextAirRecasts(boolean onGround, int airRecastsUsed) {
        if (onGround) {
            return 0;
        }
        return Math.max(0, airRecastsUsed) + 1;
    }
}
