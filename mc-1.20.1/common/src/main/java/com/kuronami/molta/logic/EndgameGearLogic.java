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

    // -- overpressure chestplate hover & boost ------------------------------

    /** Ticks of continuous airborne jump hold before the boost arms (a normal jump never boosts). */
    public static final int BOOST_ARM_TICKS = 5;
    /** Steam the chestplate hover burns per tick, in mB. */
    public static final int HOVER_STEAM_COST_MB_PER_TICK = 3;
    /** Steam the chestplate vertical boost burns per tick, in mB. */
    public static final int BOOST_STEAM_COST_MB_PER_TICK = 6;
    /** Upward speed cap of the boost, in blocks per tick. */
    public static final double BOOST_MAX_UP_SPEED = 0.32;
    /** Upward acceleration added per boost tick. */
    public static final double BOOST_ACCEL = 0.09;
    /** Vertical damping while hovering: keeps the height steady. */
    public static final double HOVER_DAMPING = 0.45;
    /** Largest fall speed the hover lets through. */
    public static final double HOVER_MAX_FALL_SPEED = 0.12;

    // -- jet armor thruster nozzles -----------------------------------------

    /** Distance behind the body center to the twin thruster nozzles, in blocks. */
    public static final double THRUSTER_BACK_OFFSET = 0.36;
    /** Sideways distance from the body center to each thruster nozzle, in blocks. */
    public static final double THRUSTER_SIDE_OFFSET = 0.22;
    /** Height above the player's feet of the twin thruster nozzles, in blocks. */
    public static final double THRUSTER_HEIGHT = 1.02;

    /** One thruster nozzle offset from the player's position, in blocks. */
    public record Nozzle(double x, double y, double z) {
    }

    /** The two back-mounted thruster nozzles, left and right of the spine. */
    public record ThrusterNozzles(Nozzle left, Nozzle right) {
        public java.util.List<Nozzle> all() {
            return java.util.List.of(left, right);
        }
    }

    /**
     * Twin thruster nozzle offsets for a body yaw in degrees. Forward on the
     * x/z plane is {@code (-sin, cos)} and right is {@code (-cos, -sin)}; both
     * nozzles sit {@link #THRUSTER_BACK_OFFSET} behind the body at
     * {@link #THRUSTER_HEIGHT}, {@link #THRUSTER_SIDE_OFFSET} to each side.
     */
    public static ThrusterNozzles thrusterOffsets(float bodyYawDeg) {
        double rad = Math.toRadians(bodyYawDeg);
        double backX = Math.sin(rad) * THRUSTER_BACK_OFFSET;
        double backZ = -Math.cos(rad) * THRUSTER_BACK_OFFSET;
        double rightX = -Math.cos(rad) * THRUSTER_SIDE_OFFSET;
        double rightZ = -Math.sin(rad) * THRUSTER_SIDE_OFFSET;
        return new ThrusterNozzles(
                new Nozzle(backX - rightX, THRUSTER_HEIGHT, backZ - rightZ),
                new Nozzle(backX + rightX, THRUSTER_HEIGHT, backZ + rightZ));
    }

    /** How the chestplate acts this tick. */
    public enum FlightMode {
        NONE,
        HOVER,
        BOOST
    }

    /**
     * Player state around the chestplate. Every flagged situation already has
     * its own movement (a vehicle, swimming, climbing, creative flight, an
     * elytra), so the chestplate stays off and burns no steam there.
     */
    public record FlightContext(boolean onGround, boolean passenger, boolean inWater, boolean inLava,
            boolean onClimbable, boolean creativeFlying, boolean fallFlying) {

        /** True when the chestplate must not act at all in this state. */
        public boolean blocksFlight() {
            return passenger || inWater || inLava || onClimbable || creativeFlying || fallFlying;
        }
    }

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

    /**
     * Flight mode from the vanilla inputs: jump boosts upward, jump while
     * sneaking hovers, and sneaking while falling also hovers. On the ground,
     * or in any state of {@link FlightContext#blocksFlight()}, nothing happens
     * (the normal jump, vehicle or swim takes over). The boost only arms after
     * {@link #BOOST_ARM_TICKS} ticks of holding jump in the air, so a normal
     * jump never fires it; the falling hover stays immediate.
     */
    public static FlightMode flightMode(boolean jumping, boolean sneaking, double deltaY,
            FlightContext context, int airborneJumpTicks) {
        if (context.onGround() || context.blocksFlight()) {
            return FlightMode.NONE;
        }
        if (jumping) {
            if (sneaking) {
                return FlightMode.HOVER;
            }
            return airborneJumpTicks >= BOOST_ARM_TICKS ? FlightMode.BOOST : FlightMode.NONE;
        }
        if (sneaking && deltaY < 0.0) {
            return FlightMode.HOVER;
        }
        return FlightMode.NONE;
    }

    /**
     * Next value of the airborne jump-hold counter. It restarts on landing or
     * release, counts up while one press stays held after takeoff, and arms at
     * once for a fresh press made in the air (a deliberate mid-air re-press).
     */
    public static int nextAirborneJumpTicks(boolean jumping, boolean wasJumping, boolean onGround,
            int current) {
        if (!jumping || onGround) {
            return 0;
        }
        if (!wasJumping) {
            return BOOST_ARM_TICKS;
        }
        return Math.min(BOOST_ARM_TICKS, Math.max(0, current) + 1);
    }

    /** Upward velocity after one boost tick, capped at {@link #BOOST_MAX_UP_SPEED}. */
    public static double boostedDeltaY(double currentDeltaY) {
        return Math.min(BOOST_MAX_UP_SPEED, Math.max(0.0, currentDeltaY) + BOOST_ACCEL);
    }

    /** Vertical velocity after one hover tick: damped towards zero, fall speed capped. */
    public static double hoveredDeltaY(double currentDeltaY) {
        double damped = currentDeltaY * HOVER_DAMPING;
        return Math.max(-HOVER_MAX_FALL_SPEED, Math.min(HOVER_MAX_FALL_SPEED, damped));
    }

    /** Steam one tick of {@code mode} costs, in mB. */
    public static int steamCostPerTick(FlightMode mode) {
        return switch (mode) {
            case BOOST -> BOOST_STEAM_COST_MB_PER_TICK;
            case HOVER -> HOVER_STEAM_COST_MB_PER_TICK;
            case NONE -> 0;
        };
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
