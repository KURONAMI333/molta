package com.kuronami.molta.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SteamGaugeMathTest {
    private static final double EPS = 1e-9;

    @Test
    void normalizedClampsToZeroOne() {
        assertEquals(0.0, SteamGaugeMath.normalized(0.0), EPS);
        assertEquals(0.0, SteamGaugeMath.normalized(-3.0), EPS);
        assertEquals(0.0, SteamGaugeMath.normalized(Double.NaN), EPS);
        assertEquals(0.25, SteamGaugeMath.normalized(3.0), EPS);
        assertEquals(0.5, SteamGaugeMath.normalized(6.0), EPS);
        assertEquals(1.0, SteamGaugeMath.normalized(12.0), EPS);
        assertEquals(1.0, SteamGaugeMath.normalized(99.0), EPS);
        assertEquals(1.0, SteamGaugeMath.normalized(Double.POSITIVE_INFINITY), EPS);
    }

    @Test
    void needleAngleSweepsMinus135ToPlus135() {
        assertEquals(-135.0, SteamGaugeMath.needleAngleDeg(0.0), EPS);
        assertEquals(-135.0, SteamGaugeMath.needleAngleDeg(-1.0), EPS);
        assertEquals(-135.0, SteamGaugeMath.needleAngleDeg(Double.NaN), EPS);
        assertEquals(-67.5, SteamGaugeMath.needleAngleDeg(3.0), EPS);
        assertEquals(0.0, SteamGaugeMath.needleAngleDeg(6.0), EPS);
        assertEquals(67.5, SteamGaugeMath.needleAngleDeg(9.0), EPS);
        assertEquals(135.0, SteamGaugeMath.needleAngleDeg(12.0), EPS);
        assertEquals(135.0, SteamGaugeMath.needleAngleDeg(40.0), EPS);
    }

    @Test
    void directionComponentsPointUpAtZero() {
        assertEquals(0.0, SteamGaugeMath.dx(0.0), EPS);
        assertEquals(-1.0, SteamGaugeMath.dy(0.0), EPS);
        assertEquals(1.0, SteamGaugeMath.dx(90.0), EPS);
        assertEquals(0.0, SteamGaugeMath.dy(90.0), EPS);
        assertEquals(-1.0, SteamGaugeMath.dx(-90.0), EPS);
        assertEquals(1.0, SteamGaugeMath.dy(180.0), EPS);
    }

    @Test
    void directionComponentsAtDialEndsPointDownOutward() {
        double half = Math.sqrt(0.5);
        assertEquals(-half, SteamGaugeMath.dx(-135.0), EPS);
        assertEquals(half, SteamGaugeMath.dy(-135.0), EPS);
        assertEquals(half, SteamGaugeMath.dx(135.0), EPS);
        assertEquals(half, SteamGaugeMath.dy(135.0), EPS);
    }
}
