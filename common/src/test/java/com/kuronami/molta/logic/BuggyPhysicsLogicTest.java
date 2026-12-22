package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuggyPhysicsLogicTest {

    private static final double EPS = 1.0E-9;

    @Test
    void fixedDimensionsAndSeat() {
        assertEquals(1.5F, BuggyPhysicsLogic.WIDTH);
        assertEquals(1.1F, BuggyPhysicsLogic.HEIGHT);
        assertEquals(0.28D, BuggyPhysicsLogic.SEAT_Y, EPS);
        // Rider eye: seat + 1.62 eye height stays under a 2-block ceiling clearance.
        assertTrue(BuggyPhysicsLogic.SEAT_Y + 1.62D < 2.0D);
    }

    @Test
    void targetSpeedsByInputMode() {
        assertEquals(BuggyPhysicsLogic.CRUISE_SPEED,
                BuggyPhysicsLogic.targetSpeed(1.0, false, false), EPS);
        assertEquals(BuggyPhysicsLogic.BOOST_SPEED,
                BuggyPhysicsLogic.targetSpeed(1.0, true, false), EPS);
        assertEquals(BuggyPhysicsLogic.SUPER_CRUISE_SPEED,
                BuggyPhysicsLogic.targetSpeed(1.0, false, true), EPS);
        assertEquals(BuggyPhysicsLogic.SUPER_BOOST_SPEED,
                BuggyPhysicsLogic.targetSpeed(1.0, true, true), EPS);
        assertEquals(-BuggyPhysicsLogic.REVERSE_SPEED,
                BuggyPhysicsLogic.targetSpeed(-1.0, true, true), EPS);
        assertEquals(0.0, BuggyPhysicsLogic.targetSpeed(0.0, true, true), EPS);
        assertEquals(BuggyPhysicsLogic.CRUISE_SPEED * 0.5,
                BuggyPhysicsLogic.targetSpeed(0.5, false, false), EPS);
    }

    @Test
    void steamCostsAndConsumption() {
        assertEquals(4, BuggyPhysicsLogic.CRUISE_STEAM_PER_TICK);
        assertEquals(12, BuggyPhysicsLogic.BOOST_STEAM_PER_TICK);
        assertEquals(BuggyPhysicsLogic.CRUISE_STEAM_PER_TICK,
                BuggyPhysicsLogic.steamCostPerTick(1.0, false));
        assertEquals(BuggyPhysicsLogic.BOOST_STEAM_PER_TICK,
                BuggyPhysicsLogic.steamCostPerTick(1.0, true));
        assertEquals(BuggyPhysicsLogic.CRUISE_STEAM_PER_TICK,
                BuggyPhysicsLogic.steamCostPerTick(-1.0, true));
        assertEquals(0, BuggyPhysicsLogic.steamCostPerTick(0.0, true));
        assertEquals(996, BuggyPhysicsLogic.consumeSteam(1_000, 4));
        assertEquals(0, BuggyPhysicsLogic.consumeSteam(3, 12));
    }

    @Test
    void coalConvertsAtTwentyPerTick() {
        assertEquals(16_000, BuggyPhysicsLogic.COAL_STEAM_MB);
        assertEquals(BuggyPhysicsLogic.COAL_STEAM_MB, BuggyPhysicsLogic.addCoalToReserve(0));
        assertEquals(20, BuggyPhysicsLogic.fuelConversionPerTick(16_000, 0));
        // 10 ticks at 20 mB/t move 200 mB from reserve to boiler.
        int reserve = 16_000;
        int boiler = 0;
        for (int tick = 0; tick < 10; tick++) {
            int moved = BuggyPhysicsLogic.fuelConversionPerTick(reserve, boiler);
            reserve -= moved;
            boiler += moved;
        }
        assertEquals(200, boiler);
        assertEquals(15_800, reserve);
        assertEquals(0, BuggyPhysicsLogic.fuelConversionPerTick(16_000, 8_000));
        assertEquals(5, BuggyPhysicsLogic.fuelConversionPerTick(5, 0));
    }

    @Test
    void bucketAndPercent() {
        assertEquals(1_000, BuggyPhysicsLogic.addBucketToBoiler(0));
        assertEquals(8_000, BuggyPhysicsLogic.addBucketToBoiler(7_900));
        assertEquals(0, BuggyPhysicsLogic.steamPercent(0));
        assertEquals(50, BuggyPhysicsLogic.steamPercent(4_000));
        assertEquals(100, BuggyPhysicsLogic.steamPercent(8_000));
    }

    @Test
    void wheelAdvancesOneTurnPerCircumference() {
        double circumference = BuggyPhysicsLogic.WHEEL_CIRCUMFERENCE_M;
        assertEquals(Math.PI * 0.55, circumference, EPS);
        assertEquals(360.0F, BuggyPhysicsLogic.advanceWheelDeg(0.0F, circumference, circumference), 1.0E-3);
        assertEquals(180.0F, BuggyPhysicsLogic.advanceWheelDeg(0.0F, circumference / 2.0, circumference), 1.0E-3);
        assertEquals(-90.0F, BuggyPhysicsLogic.advanceWheelDeg(0.0F, -circumference / 4.0, circumference), 1.0E-3);
        assertEquals(45.0F, BuggyPhysicsLogic.advanceWheelDeg(45.0F, 0.0, circumference), EPS);
        assertEquals(45.0F, BuggyPhysicsLogic.advanceWheelDeg(45.0F, 1.0, 0.0), EPS);
    }

    @Test
    void approachSpeedIsRateLimited() {
        assertEquals(0.04, BuggyPhysicsLogic.approachSpeed(0.0, 0.8), EPS);
        assertEquals(0.8, BuggyPhysicsLogic.approachSpeed(0.79, 0.8), EPS);
        assertEquals(-0.04, BuggyPhysicsLogic.approachSpeed(0.0, -0.25), EPS);
        assertEquals(0.0, BuggyPhysicsLogic.approachSpeed(0.02, 0.0), EPS);
    }

    @Test
    void signedDistanceFollowsFacing() {
        assertEquals(2.0, BuggyPhysicsLogic.signedDistance(2.0, 0.0, 1.0, 0.0), EPS);
        assertEquals(-3.0, BuggyPhysicsLogic.signedDistance(0.0, 3.0, 0.0, -1.0), EPS);
        assertEquals(0.0, BuggyPhysicsLogic.signedDistance(1.0, 1.0, 0.0, 0.0), EPS);
    }

    @Test
    void steeringReversesInReverseAndPivotsAtZeroThrottle() {
        // Positive strafe is left input, so it turns left (negative yaw).
        assertEquals(-BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(1.0F, 1.0F), 1.0E-6F);
        assertEquals(BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(1.0F, -1.0F), 1.0E-6F);
        // Reversing flips steering like a car.
        assertEquals(BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(-1.0F, 1.0F), 1.0E-6F);
        assertEquals(-BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(-1.0F, -1.0F), 1.0E-6F);
        // With no throttle the buggy pivots slowly toward the input side.
        assertEquals(-BuggyPhysicsLogic.PIVOT_STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(0.0F, 1.0F), 1.0E-6F);
        assertEquals(BuggyPhysicsLogic.PIVOT_STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(0.0F, -1.0F), 1.0E-6F);
        assertEquals(0.0F, BuggyPhysicsLogic.steerYawDelta(1.0F, 0.0F), 1.0E-6F);
        assertEquals(0.0F, BuggyPhysicsLogic.steerYawDelta(0.0F, 0.0F), 1.0E-6F);
    }

    @Test
    void steeringClampsInputsToFullRange() {
        assertEquals(-BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(5.0F, 2.0F), 1.0E-6F);
        assertEquals(-BuggyPhysicsLogic.STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(-5.0F, -2.0F), 1.0E-6F);
        assertEquals(-BuggyPhysicsLogic.PIVOT_STEER_RATE_DEG,
                BuggyPhysicsLogic.steerYawDelta(0.0F, 3.0F), 1.0E-6F);
    }
}
