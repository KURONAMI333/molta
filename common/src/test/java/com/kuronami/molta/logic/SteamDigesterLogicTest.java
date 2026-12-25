package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamDigesterLogicTest {

    private static final double EPS = 1.0e-6;

    @Test
    void evaluatePressureGateChecksBounds() {
        assertEquals(SteamPressureLogic.PressureGate.TOO_LOW,
                SteamDigesterLogic.evaluatePressureGate(2.5, 3.0F, 6.0F));
        assertEquals(SteamPressureLogic.PressureGate.OK,
                SteamDigesterLogic.evaluatePressureGate(3.0, 3.0F, 6.0F));
        assertEquals(SteamPressureLogic.PressureGate.OK,
                SteamDigesterLogic.evaluatePressureGate(4.5, 3.0F, 6.0F));
        assertEquals(SteamPressureLogic.PressureGate.OK,
                SteamDigesterLogic.evaluatePressureGate(6.0, 3.0F, 6.0F));
        assertEquals(SteamPressureLogic.PressureGate.TOO_HIGH,
                SteamDigesterLogic.evaluatePressureGate(6.2, 3.0F, 6.0F));
        assertEquals(SteamPressureLogic.PressureGate.OK,
                SteamDigesterLogic.evaluatePressureGate(11.0, 3.0F, 0.0F));

        assertTrue(SteamDigesterLogic.canProcess(3.0, 3.0F, 0.0F));
        assertFalse(SteamDigesterLogic.canProcess(2.9, 3.0F, 0.0F));
        assertFalse(SteamDigesterLogic.canProcess(6.5, 3.0F, 6.0F));
    }

    @Test
    void computeBlowdownDrainClampsToAvailableSteam() {
        assertEquals(400, SteamDigesterLogic.computeBlowdownDrain(2000, 400));
        assertEquals(250, SteamDigesterLogic.computeBlowdownDrain(250, 400));
        assertEquals(0, SteamDigesterLogic.computeBlowdownDrain(0, 400));
        assertEquals(0, SteamDigesterLogic.computeBlowdownDrain(-50, 400));
        assertEquals(0, SteamDigesterLogic.computeBlowdownDrain(1000, 0));
        assertEquals(0, SteamDigesterLogic.computeBlowdownDrain(1000, -10));
    }

    @Test
    void needleAngleRadMapsZeroMidAndMax() {
        assertEquals(Math.toRadians(-135.0), SteamDigesterLogic.needleAngleRad(0.0, 12.0), EPS);
        assertEquals(Math.toRadians(-135.0), SteamDigesterLogic.needleAngleRad(-2.0, 12.0), EPS);
        assertEquals(Math.toRadians(-135.0), SteamDigesterLogic.needleAngleRad(Double.NaN, 12.0), EPS);
        assertEquals(Math.toRadians(-135.0), SteamDigesterLogic.needleAngleRad(5.0, 0.0), EPS);
        assertEquals(0.0, SteamDigesterLogic.needleAngleRad(6.0, 12.0), EPS);
        assertEquals(Math.toRadians(135.0), SteamDigesterLogic.needleAngleRad(12.0, 12.0), EPS);
        assertEquals(Math.toRadians(135.0), SteamDigesterLogic.needleAngleRad(24.0, 12.0), EPS);
    }

    @Test
    void reliefHissTriggersEvery25TicksOnlyWhenTooHigh() {
        assertFalse(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.TOO_HIGH, 0));
        assertFalse(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.TOO_HIGH, 24));
        assertTrue(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.TOO_HIGH, 25));
        assertTrue(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.TOO_HIGH, 50));
        assertFalse(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.OK, 25));
        assertFalse(SteamDigesterLogic.shouldTriggerReliefHiss(SteamPressureLogic.PressureGate.TOO_LOW, 25));
    }
}
