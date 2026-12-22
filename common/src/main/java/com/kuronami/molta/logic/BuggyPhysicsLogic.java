package com.kuronami.molta.logic;

/**
 * Steam buggy driving rules (pure Java, no Minecraft types): target speeds,
 * steam and fuel bookkeeping, and the wheel angle advance from travelled
 * distance. Speeds are in blocks per tick along the buggy's facing.
 */
public final class BuggyPhysicsLogic {

    /** Hitbox width, in blocks. */
    public static final float WIDTH = 1.5F;
    /** Hitbox height, in blocks. */
    public static final float HEIGHT = 1.1F;
    /** Seat height above the buggy origin, in blocks. */
    public static final double SEAT_Y = 0.28D;
    /** Cruise speed with plain steam, blocks per tick. */
    public static final double CRUISE_SPEED = 0.8D;
    /** Boosted speed with plain steam (jump held), blocks per tick. */
    public static final double BOOST_SPEED = 1.0D;
    /** Reverse speed, blocks per tick. */
    public static final double REVERSE_SPEED = 0.25D;
    /** Cruise speed while supercharged, blocks per tick. */
    public static final double SUPER_CRUISE_SPEED = 0.95D;
    /** Boosted speed while supercharged, blocks per tick. */
    public static final double SUPER_BOOST_SPEED = 1.15D;
    /** Built-in boiler capacity, in mB. */
    public static final int BOILER_CAPACITY_MB = 8_000;
    /** Steam burned per tick while cruising or reversing, in mB. */
    public static final int CRUISE_STEAM_PER_TICK = 4;
    /** Steam burned per tick while boosting, in mB. */
    public static final int BOOST_STEAM_PER_TICK = 12;
    /** Steam one coal or charcoal turns into in the reserve fuel, in mB. */
    public static final int COAL_STEAM_MB = 16_000;
    /** Steam one steam bucket adds to the boiler, in mB. */
    public static final int STEAM_BUCKET_MB = 1_000;
    /** Reserve fuel converted into boiler steam per tick, in mB. */
    public static final int FUEL_CONVERT_PER_TICK = 20;
    /** Largest reserve fuel store, in mB (four coals). */
    public static final int RESERVE_CAP_MB = 64_000;
    /** Wheel circumference (0.55 m diameter wheels), in blocks. */
    public static final double WHEEL_CIRCUMFERENCE_M = Math.PI * 0.55;
    /** Forward speed gained or shed per tick, in blocks per tick. */
    public static final double ACCEL_PER_TICK = 0.04D;
    /** Steering yaw rate at full forward input, in degrees per tick. */
    public static final float STEER_RATE_DEG = 2.2F;
    /** Pivot steering yaw rate with no throttle, in degrees per tick. */
    public static final float PIVOT_STEER_RATE_DEG = 1.1F;

    private BuggyPhysicsLogic() {
    }

    /** Clamps a boiler charge into {@code [0, BOILER_CAPACITY_MB]}. */
    public static int clampBoiler(int steamMb) {
        return Math.max(0, Math.min(BOILER_CAPACITY_MB, steamMb));
    }

    /** Free boiler space left at {@code steamMb}. */
    public static int boilerSpaceLeft(int steamMb) {
        return BOILER_CAPACITY_MB - clampBoiler(steamMb);
    }

    /** Clamps a reserve-fuel amount into {@code [0, RESERVE_CAP_MB]}. */
    public static int clampReserve(int reserveMb) {
        return Math.max(0, Math.min(RESERVE_CAP_MB, reserveMb));
    }

    /**
     * Signed target speed for a forward input in {@code [-1, 1]}
     * (positive presses forward, negative reverses). Boost and the
     * supercharged state only raise the forward speeds.
     */
    public static double targetSpeed(double forwardInput, boolean boosting, boolean supercharged) {
        double input = Math.max(-1.0, Math.min(1.0, forwardInput));
        if (input > 0.0) {
            double top = boosting
                    ? (supercharged ? SUPER_BOOST_SPEED : BOOST_SPEED)
                    : (supercharged ? SUPER_CRUISE_SPEED : CRUISE_SPEED);
            return top * input;
        }
        if (input < 0.0) {
            return -REVERSE_SPEED * -input;
        }
        return 0.0;
    }

    /** Steam burned in one tick for the given input; boosting costs more. */
    public static int steamCostPerTick(double forwardInput, boolean boosting) {
        if (forwardInput == 0.0) {
            return 0;
        }
        return boosting && forwardInput > 0.0 ? BOOST_STEAM_PER_TICK : CRUISE_STEAM_PER_TICK;
    }

    /** Boiler charge after paying {@code costMb}, never below zero. */
    public static int consumeSteam(int steamMb, int costMb) {
        return clampBoiler(steamMb - Math.max(0, costMb));
    }

    /**
     * Reserve fuel turned into boiler steam in one tick: at most
     * {@link #FUEL_CONVERT_PER_TICK}, limited by the reserve and the
     * boiler's free space.
     */
    public static int fuelConversionPerTick(int reserveMb, int boilerMb) {
        return Math.max(0, Math.min(FUEL_CONVERT_PER_TICK,
                Math.min(clampReserve(reserveMb), boilerSpaceLeft(boilerMb))));
    }

    /** Reserve fuel added by one coal, clamped to the reserve capacity. */
    public static int addCoalToReserve(int reserveMb) {
        return clampReserve(clampReserve(reserveMb) + COAL_STEAM_MB);
    }

    /** Boiler charge after pouring in one steam bucket. */
    public static int addBucketToBoiler(int steamMb) {
        return clampBoiler(clampBoiler(steamMb) + STEAM_BUCKET_MB);
    }

    /** Boiler charge as a whole percent (0..100) for syncing. */
    public static int steamPercent(int steamMb) {
        return Math.round(100.0F * clampBoiler(steamMb) / BOILER_CAPACITY_MB);
    }

    /** Moves {@code current} toward {@code target} by at most one tick of acceleration. */
    public static double approachSpeed(double current, double target) {
        if (current < target) {
            return Math.min(target, current + ACCEL_PER_TICK);
        }
        return Math.max(target, current - ACCEL_PER_TICK);
    }

    /**
     * Wheel angle after travelling {@code signedDist} blocks (negative when
     * rolling backward): one full turn per wheel circumference.
     */
    public static float advanceWheelDeg(float deg, double signedDist, double circumference) {
        if (circumference <= 0.0) {
            return deg;
        }
        return (float) (deg + signedDist / circumference * 360.0);
    }

    /**
     * Signed yaw change for one tick of steering. Positive strafe input is
     * left (Minecraft's {@code xxa}) and negative yaw turns left. Forward
     * motion steers normally, reverse flips the turn like a car, and zero
     * throttle pivots slowly in place.
     */
    public static float steerYawDelta(float forwardInput, float strafeInput) {
        float forward = Math.max(-1.0F, Math.min(1.0F, forwardInput));
        float strafe = Math.max(-1.0F, Math.min(1.0F, strafeInput));
        if (strafe == 0.0F) {
            return 0.0F;
        }
        if (forward == 0.0F) {
            return -strafe * PIVOT_STEER_RATE_DEG;
        }
        return -strafe * STEER_RATE_DEG * forward;
    }

    /** Signed distance along a facing direction from a displacement. */
    public static double signedDistance(double dx, double dz, double facingX, double facingZ) {
        return dx * facingX + dz * facingZ;
    }
}
