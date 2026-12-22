package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EndgameGearLogicTest {

    @Test
    void constantsMatchTheBeta09Design() {
        assertEquals(64_000, EndgameGearLogic.OVERPRESSURE_CHEST_CAPACITY_MB);
        assertEquals(10.0, EndgameGearLogic.OVERPRESSURE_DASH_DISTANCE);
        assertEquals(40, EndgameGearLogic.OVERPRESSURE_DASH_COOLDOWN_TICKS);
        assertEquals(120, EndgameGearLogic.OVERPRESSURE_DASH_STEAM_COST_MB);
        assertEquals(5.0F, EndgameGearLogic.SHOCKWAVE_MIN_FALL_HEIGHT);
        assertEquals(4.5, EndgameGearLogic.SHOCKWAVE_RADIUS);
        assertEquals(8.0F, EndgameGearLogic.SHOCKWAVE_MIN_DAMAGE);
        assertEquals(16.0F, EndgameGearLogic.SHOCKWAVE_MAX_DAMAGE);
        assertEquals(200, EndgameGearLogic.SHOCKWAVE_STEAM_COST_MB);

        assertEquals(11.0F, EndgameGearLogic.PILE_HAMMER_ATTACK_DAMAGE);
        assertEquals(4.5, EndgameGearLogic.PILE_HAMMER_WAVE_RANGE);
        assertEquals(15.0F, EndgameGearLogic.PILE_HAMMER_WAVE_DAMAGE);
        assertEquals(300, EndgameGearLogic.PILE_HAMMER_WAVE_STEAM_COST_MB);
        assertEquals(50, EndgameGearLogic.PILE_HAMMER_WAVE_COOLDOWN_TICKS);
        assertEquals(10, EndgameGearLogic.PILE_HAMMER_MIN_CHARGE_TICKS);

        assertEquals(48.0, EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_RANGE);
        assertEquals(1.8, EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_REEL_MULT);
        assertEquals(2, EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_MAX_AIR_RECASTS);
        assertEquals(120, EndgameGearLogic.HIGH_PRESSURE_GRAPPLE_STEAM_COST_MB);

        assertEquals(12_000, EndgameGearLogic.CORE_AUTOMATON_CAPACITY_MB);
        assertEquals(1.45, EndgameGearLogic.CORE_AUTOMATON_SPEED_MULT);
        assertEquals(2.0, EndgameGearLogic.CORE_AUTOMATON_WORK_SPEED_MULT);
    }

    @Test
    void landingShockwaveIsOffBelowFiveBlocks() {
        assertEquals(0.0F, EndgameGearLogic.computeLandingShockwaveDamage(0.0F));
        assertEquals(0.0F, EndgameGearLogic.computeLandingShockwaveDamage(4.9F));
    }

    @Test
    void landingShockwaveStartsAtMinimumDamageAtFiveBlocks() {
        assertEquals(8.0F, EndgameGearLogic.computeLandingShockwaveDamage(5.0F));
    }

    @Test
    void landingShockwaveReachesMaximumAtTwentyBlocks() {
        assertEquals(16.0F, EndgameGearLogic.computeLandingShockwaveDamage(20.0F));
    }

    @Test
    void landingShockwaveClampsAboveTheFullHeight() {
        assertEquals(16.0F, EndgameGearLogic.computeLandingShockwaveDamage(100.0F));
    }

    @Test
    void landingShockwaveRampsMonotonically() {
        float previous = 0.0F;
        for (float fall = 0.0F; fall <= 30.0F; fall += 0.5F) {
            float damage = EndgameGearLogic.computeLandingShockwaveDamage(fall);
            assertTrue(damage >= previous, "damage decreased at fall " + fall);
            assertTrue(damage >= 0.0F && damage <= 16.0F, "damage out of range at fall " + fall);
            previous = damage;
        }
        float mid = EndgameGearLogic.computeLandingShockwaveDamage(12.5F);
        assertTrue(mid > 8.0F && mid < 16.0F, "mid fall damage not between min and max: " + mid);
    }

    @Test
    void airRecastCapAllowsTwoRecastsThenRefuses() {
        assertTrue(EndgameGearLogic.canAirRecast(false, 0));
        assertTrue(EndgameGearLogic.canAirRecast(false, 1));
        assertFalse(EndgameGearLogic.canAirRecast(false, 2));
        assertFalse(EndgameGearLogic.canAirRecast(false, 3));
        assertTrue(EndgameGearLogic.canAirRecast(true, 2));
        assertTrue(EndgameGearLogic.canAirRecast(true, 0));
    }

    @Test
    void nextAirRecastsCountsUpInAirAndResetsOnGround() {
        assertEquals(1, EndgameGearLogic.nextAirRecasts(false, 0));
        assertEquals(2, EndgameGearLogic.nextAirRecasts(false, 1));
        assertEquals(0, EndgameGearLogic.nextAirRecasts(true, 2));
        assertEquals(0, EndgameGearLogic.nextAirRecasts(true, 0));
    }

    private static final EndgameGearLogic.FlightContext AIRBORNE =
            new EndgameGearLogic.FlightContext(false, false, false, false, false, false, false);

    @Test
    void flightModeUsesOnlyVanillaKeys() {
        EndgameGearLogic.FlightContext onGround =
                new EndgameGearLogic.FlightContext(true, false, false, false, false, false, false);
        assertEquals(EndgameGearLogic.FlightMode.NONE,
                EndgameGearLogic.flightMode(true, false, 0.0, onGround, EndgameGearLogic.BOOST_ARM_TICKS));
        assertEquals(EndgameGearLogic.FlightMode.BOOST,
                EndgameGearLogic.flightMode(true, false, -0.2, AIRBORNE, EndgameGearLogic.BOOST_ARM_TICKS));
        assertEquals(EndgameGearLogic.FlightMode.HOVER,
                EndgameGearLogic.flightMode(true, true, 0.1, AIRBORNE, 0));
        assertEquals(EndgameGearLogic.FlightMode.HOVER,
                EndgameGearLogic.flightMode(false, true, -0.3, AIRBORNE, 0));
        assertEquals(EndgameGearLogic.FlightMode.NONE,
                EndgameGearLogic.flightMode(false, true, 0.4, AIRBORNE, 0));
        assertEquals(EndgameGearLogic.FlightMode.NONE,
                EndgameGearLogic.flightMode(false, false, -0.3, AIRBORNE, 0));
    }

    @Test
    void boostArmsOnlyAfterFiveAirborneTicks() {
        assertEquals(5, EndgameGearLogic.BOOST_ARM_TICKS);
        for (int tick = 0; tick < EndgameGearLogic.BOOST_ARM_TICKS; tick++) {
            assertEquals(EndgameGearLogic.FlightMode.NONE,
                    EndgameGearLogic.flightMode(true, false, -0.2, AIRBORNE, tick),
                    "boost fired after only " + tick + " airborne ticks");
        }
        assertEquals(EndgameGearLogic.FlightMode.BOOST,
                EndgameGearLogic.flightMode(true, false, -0.2, AIRBORNE, EndgameGearLogic.BOOST_ARM_TICKS));
    }

    @Test
    void hoverStaysImmediateWhileFalling() {
        assertEquals(EndgameGearLogic.FlightMode.HOVER,
                EndgameGearLogic.flightMode(false, true, -0.5, AIRBORNE, 0));
    }

    @Test
    void blockedContextsDisableFlight() {
        java.util.List<EndgameGearLogic.FlightContext> blocked = java.util.List.of(
                new EndgameGearLogic.FlightContext(false, true, false, false, false, false, false),
                new EndgameGearLogic.FlightContext(false, false, true, false, false, false, false),
                new EndgameGearLogic.FlightContext(false, false, false, true, false, false, false),
                new EndgameGearLogic.FlightContext(false, false, false, false, true, false, false),
                new EndgameGearLogic.FlightContext(false, false, false, false, false, true, false),
                new EndgameGearLogic.FlightContext(false, false, false, false, false, false, true));
        for (EndgameGearLogic.FlightContext context : blocked) {
            assertTrue(context.blocksFlight(), "context must block flight: " + context);
            assertEquals(EndgameGearLogic.FlightMode.NONE,
                    EndgameGearLogic.flightMode(true, false, -0.2, context, 20), "boost in " + context);
            assertEquals(EndgameGearLogic.FlightMode.NONE,
                    EndgameGearLogic.flightMode(true, true, 0.0, context, 20), "hover in " + context);
            assertEquals(EndgameGearLogic.FlightMode.NONE,
                    EndgameGearLogic.flightMode(false, true, -0.5, context, 20), "fall hover in " + context);
        }
        assertFalse(AIRBORNE.blocksFlight());
    }

    @Test
    void airborneJumpCounterArmsAfterTakeoffHoldOrMidAirPress() {
        int ticks = EndgameGearLogic.nextAirborneJumpTicks(true, false, true, 0);
        assertEquals(0, ticks, "a press on the ground starts unarmed");
        for (int expected = 1; expected <= EndgameGearLogic.BOOST_ARM_TICKS; expected++) {
            ticks = EndgameGearLogic.nextAirborneJumpTicks(true, true, false, ticks);
            assertEquals(expected, ticks);
        }
        assertEquals(EndgameGearLogic.BOOST_ARM_TICKS,
                EndgameGearLogic.nextAirborneJumpTicks(true, true, false, ticks), "counter saturates");
        assertEquals(0, EndgameGearLogic.nextAirborneJumpTicks(false, true, false, ticks), "release resets");
        assertEquals(EndgameGearLogic.BOOST_ARM_TICKS,
                EndgameGearLogic.nextAirborneJumpTicks(true, false, false, 0),
                "a fresh press in the air arms at once");
        assertEquals(0, EndgameGearLogic.nextAirborneJumpTicks(true, true, true, 3), "landing resets");
    }

    @Test
    void boostClimbsAndCaps() {
        double vy = 0.0;
        for (int tick = 0; tick < 20; tick++) {
            vy = EndgameGearLogic.boostedDeltaY(vy);
            assertTrue(vy > 0.0, "boost did not climb at tick " + tick);
            assertTrue(vy <= EndgameGearLogic.BOOST_MAX_UP_SPEED, "boost exceeded the cap: " + vy);
        }
        assertEquals(EndgameGearLogic.BOOST_MAX_UP_SPEED, vy, 1.0E-9);
        assertEquals(EndgameGearLogic.BOOST_ACCEL, EndgameGearLogic.boostedDeltaY(-0.5), 1.0E-9);
    }

    @Test
    void hoverDampsTowardsZeroAndCapsFall() {
        assertEquals(0.0, EndgameGearLogic.hoveredDeltaY(0.0), 1.0E-9);
        double damped = EndgameGearLogic.hoveredDeltaY(0.2);
        assertTrue(damped > 0.0 && damped < 0.2, "hover did not damp upward motion: " + damped);
        assertEquals(-EndgameGearLogic.HOVER_MAX_FALL_SPEED, EndgameGearLogic.hoveredDeltaY(-5.0), 1.0E-9);
        double vy = -5.0;
        for (int tick = 0; tick < 30; tick++) {
            vy = EndgameGearLogic.hoveredDeltaY(vy);
        }
        assertTrue(Math.abs(vy) <= EndgameGearLogic.HOVER_MAX_FALL_SPEED + 1.0E-9,
                "hover never reached a steady fall: " + vy);
    }

    @Test
    void flightSteamCosts() {
        assertEquals(3, EndgameGearLogic.steamCostPerTick(EndgameGearLogic.FlightMode.HOVER));
        assertEquals(6, EndgameGearLogic.steamCostPerTick(EndgameGearLogic.FlightMode.BOOST));
        assertEquals(0, EndgameGearLogic.steamCostPerTick(EndgameGearLogic.FlightMode.NONE));
        assertTrue(EndgameGearLogic.BOOST_STEAM_COST_MB_PER_TICK
                > EndgameGearLogic.HOVER_STEAM_COST_MB_PER_TICK);
    }

    @Test
    void thrusterNozzlesSitBehindTheBodyOnBothSides() {
        EndgameGearLogic.ThrusterNozzles south = EndgameGearLogic.thrusterOffsets(0.0F);
        assertEquals(0.22, south.left().x(), 1.0E-9);
        assertEquals(-0.22, south.right().x(), 1.0E-9);
        assertEquals(EndgameGearLogic.THRUSTER_HEIGHT, south.left().y(), 1.0E-9);
        assertEquals(-EndgameGearLogic.THRUSTER_BACK_OFFSET, south.left().z(), 1.0E-9);
        assertEquals(-EndgameGearLogic.THRUSTER_BACK_OFFSET, south.right().z(), 1.0E-9);
        assertEquals(2, south.all().size());

        EndgameGearLogic.ThrusterNozzles west = EndgameGearLogic.thrusterOffsets(90.0F);
        assertEquals(EndgameGearLogic.THRUSTER_BACK_OFFSET, west.left().x(), 1.0E-9);
        assertEquals(EndgameGearLogic.THRUSTER_BACK_OFFSET, west.right().x(), 1.0E-9);
        assertEquals(-0.22, west.right().z(), 1.0E-9);
        assertEquals(0.22, west.left().z(), 1.0E-9);
        double expectedRadius = Math.hypot(EndgameGearLogic.THRUSTER_BACK_OFFSET,
                EndgameGearLogic.THRUSTER_SIDE_OFFSET);
        for (EndgameGearLogic.Nozzle nozzle : west.all()) {
            assertEquals(expectedRadius, Math.hypot(nozzle.x(), nozzle.z()), 1.0E-9,
                    "nozzle must keep its distance from the body center: " + nozzle);
        }
    }

    @Test
    void threeLeapsArePossibleBeforeLanding() {
        int used = EndgameGearLogic.nextAirRecasts(true, 0);
        assertTrue(EndgameGearLogic.canAirRecast(false, used));
        used = EndgameGearLogic.nextAirRecasts(false, used);
        assertTrue(EndgameGearLogic.canAirRecast(false, used));
        used = EndgameGearLogic.nextAirRecasts(false, used);
        assertFalse(EndgameGearLogic.canAirRecast(false, used));
        assertEquals(2, used);
    }
}
