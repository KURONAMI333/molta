package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PipeFluidLevelLogicTest {

    private static final float EPS = 1e-5f;

    @Test
    void gasFillsWindowAndEmptyIsAlwaysZero() {
        assertEquals(0.0f, PipeFluidLevelLogic.fillFraction(0, 1000, true), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.fillFraction(-5, 1000, true), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.fillFraction(0, 1000, false), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(1, 1000, true), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(1000, 1000, true), EPS);
    }

    @Test
    void liquidFollowsAmountWithEightPercentFloor() {
        assertEquals(0.08f, PipeFluidLevelLogic.fillFraction(1, 1000, false), EPS);
        assertEquals(0.08f, PipeFluidLevelLogic.fillFraction(50, 1000, false), EPS);
        assertEquals(0.08f, PipeFluidLevelLogic.fillFraction(80, 1000, false), EPS);
        assertEquals(0.5f, PipeFluidLevelLogic.fillFraction(500, 1000, false), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(1000, 1000, false), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(5000, 1000, false), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.fillFraction(-10, 1000, false), EPS);
    }

    @Test
    void liquidHandlesZeroOrNegativeCapacitySafely() {
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(100, 0, false), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.fillFraction(100, -50, false), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.fillFraction(0, 0, false), EPS);
    }

    @Test
    void smoothStepWithNonPositiveDeltaReturnsDisplayed() {
        assertEquals(0.25f, PipeFluidLevelLogic.smoothStep(0.25f, 1.0f, 0.0f), EPS);
        assertEquals(0.25f, PipeFluidLevelLogic.smoothStep(0.25f, 1.0f, -2.0f), EPS);
        assertEquals(0.25f, PipeFluidLevelLogic.smoothStep(0.25f, 1.0f, Float.NaN), EPS);
    }

    @Test
    void smoothStepExponentiallyApproachesTarget() {
        float expected = (float) (1.0 - Math.exp(-0.28));
        float stepped = PipeFluidLevelLogic.smoothStep(0.0f, 1.0f, 1.0f);
        assertEquals(expected, stepped, EPS);
        assertEquals(expected, PipeFluidLevelLogic.smoothStep(0.0f, 1.0f, 1.0f), EPS);
        assertTrueMonotonic(stepped, 1.0f);
        float down = PipeFluidLevelLogic.smoothStep(1.0f, 0.0f, 1.0f);
        assertEquals(1.0f - expected, down, EPS);
        assertEquals(0.5f, PipeFluidLevelLogic.smoothStep(0.5f, 0.5f, 1.0f), EPS);
    }

    private static void assertTrueMonotonic(float near, float target) {
        if (!(near > 0.0f && near < target)) {
            throw new AssertionError("expected value between 0 and target, got " + near);
        }
    }

    @Test
    void smoothStepSnapsWithinEpsilon() {
        assertEquals(1.0f, PipeFluidLevelLogic.smoothStep(0.999f, 1.0f, 1.0f), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.smoothStep(0.001f, 0.0f, 1.0f), EPS);
        assertEquals(1.0f, PipeFluidLevelLogic.smoothStep(0.0f, 1.0f, 100.0f), EPS);
        assertEquals(0.0f, PipeFluidLevelLogic.smoothStep(1.0f, 0.0f, 100.0f), EPS);
    }

    @Test
    void topYClampsFraction() {
        float min = 5.1f / 16.0f;
        float max = 10.9f / 16.0f;
        assertEquals(min, PipeFluidLevelLogic.topY(min, max, 0.0f), EPS);
        assertEquals(max, PipeFluidLevelLogic.topY(min, max, 1.0f), EPS);
        assertEquals((min + max) / 2.0f, PipeFluidLevelLogic.topY(min, max, 0.5f), EPS);
        assertEquals(min, PipeFluidLevelLogic.topY(min, max, -1.0f), EPS);
        assertEquals(max, PipeFluidLevelLogic.topY(min, max, 2.0f), EPS);
        assertEquals(min, PipeFluidLevelLogic.topY(min, max, Float.NaN), EPS);
        assertEquals(2.5f / 16.0f, PipeFluidLevelLogic.topY(2.5f / 16.0f, 13.5f / 16.0f, 0.0f), EPS);
        assertEquals(13.5f / 16.0f, PipeFluidLevelLogic.topY(2.5f / 16.0f, 13.5f / 16.0f, 1.0f), EPS);
    }
}
