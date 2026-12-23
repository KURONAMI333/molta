package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpoutSurfaceLogicTest {

    private static final float EPS = 1e-5f;

    @Test
    void troughSurfaceSpansTwoPointEightToSevenPointTwoPixels() {
        assertEquals(2.8f / 16.0f, SpoutSurfaceLogic.troughSurfaceY(0, 1152), EPS);
        assertEquals(7.2f / 16.0f, SpoutSurfaceLogic.troughSurfaceY(1152, 1152), EPS);
        assertEquals(5.0f / 16.0f, SpoutSurfaceLogic.troughSurfaceY(576, 1152), EPS);
        assertEquals(0.175f, SpoutSurfaceLogic.troughSurfaceY(-100, 1152), EPS);
        assertEquals(0.45f, SpoutSurfaceLogic.troughSurfaceY(99999, 1152), EPS);
        assertEquals(2.8f / 16.0f, SpoutSurfaceLogic.troughSurfaceY(500, 0), EPS);
    }

    @Test
    void castingStamperSurfaceAccountsForPartOffsetAndClamps() {
        assertEquals(10.5f / 16.0f, SpoutSurfaceLogic.castingStamperSurfaceY(0), EPS);
        assertEquals(0.05f, SpoutSurfaceLogic.castingStamperSurfaceY(1), EPS);
        assertEquals(1.0f, SpoutSurfaceLogic.castingStamperSurfaceY(-1), EPS);
        assertEquals(0.05f, SpoutSurfaceLogic.castingStamperSurfaceY(10), EPS);
        assertEquals(0.65625f, SpoutSurfaceLogic.castingStamperSurfaceY(0), EPS);
    }

    @Test
    void alloyMixerSurfaceClampsAtOneBlockAndTopPartSitsAtPointEightFive() {
        assertEquals(1.0f, SpoutSurfaceLogic.alloyMixerSurfaceY(0), EPS);
        assertEquals(29.6f / 16.0f - 1.0f, SpoutSurfaceLogic.alloyMixerSurfaceY(1), EPS);
        assertEquals(0.85f, SpoutSurfaceLogic.alloyMixerSurfaceY(1), EPS);
        assertEquals(0.05f, SpoutSurfaceLogic.alloyMixerSurfaceY(2), EPS);
        assertEquals(1.0f, SpoutSurfaceLogic.alloyMixerSurfaceY(-1), EPS);
        assertEquals(0.05f, SpoutSurfaceLogic.alloyMixerSurfaceY(99), EPS);
    }

    @Test
    void largeBronzeTankSurfaceFollowsFillAndControllerOffset() {
        assertEquals(9.05f / 16.0f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(0, 256_000, 0), EPS);
        assertEquals(0.565625f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(0, 256_000, 0), EPS);
        assertEquals(0.05f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(0, 256_000, 1), EPS);
        assertEquals(0.46875f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(128_000, 256_000, 1), EPS);
        assertEquals(1.0f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(256_000, 256_000, 0), EPS);
        assertEquals(1.0f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(999_999, 256_000, -1), EPS);
        assertEquals(0.565625f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(-50, 256_000, 0), EPS);
        assertEquals(0.565625f, SpoutSurfaceLogic.largeBronzeTankSurfaceY(1000, 0, 0), EPS);
    }

    @Test
    void chainedSpoutSurfaceIsTenPixels() {
        assertEquals(10.0f / 16.0f, SpoutSurfaceLogic.chainedSpoutSurfaceY(), EPS);
        assertEquals(0.625f, SpoutSurfaceLogic.chainedSpoutSurfaceY(), EPS);
    }

    @Test
    void fallbackSurfaceValidatesShapeHeight() {
        assertEquals(0.5f, SpoutSurfaceLogic.fallbackSurfaceY(0.5), EPS);
        assertEquals(0.0501f, SpoutSurfaceLogic.fallbackSurfaceY(0.0501), EPS);
        assertEquals(1.0f, SpoutSurfaceLogic.fallbackSurfaceY(1.0), EPS);
        assertEquals(0.75f, SpoutSurfaceLogic.fallbackSurfaceY(0.05), EPS);
        assertEquals(0.75f, SpoutSurfaceLogic.fallbackSurfaceY(0.0), EPS);
        assertEquals(0.75f, SpoutSurfaceLogic.fallbackSurfaceY(-0.3), EPS);
        assertEquals(0.75f, SpoutSurfaceLogic.fallbackSurfaceY(1.0001), EPS);
        assertEquals(0.75f, SpoutSurfaceLogic.fallbackSurfaceY(Double.NaN), EPS);
    }

    @Test
    void streamBottomSinksTwoHundredthsBelowSurfaceAndWorksAtNegativeY() {
        assertEquals((0.45f - 0.02f) - 1.0f, SpoutSurfaceLogic.streamBottomY(1, 0.45f), EPS);
        assertEquals(-0.57f, SpoutSurfaceLogic.streamBottomY(1, 0.45f), EPS);
        assertEquals((0.175f - 0.02f) - 5.0f, SpoutSurfaceLogic.streamBottomY(5, 0.175f), EPS);
        assertEquals(-4.845f, SpoutSurfaceLogic.streamBottomY(5, 0.175f), EPS);
        // Distances below one clamp to one block.
        assertEquals(-0.57f, SpoutSurfaceLogic.streamBottomY(0, 0.45f), EPS);
        assertEquals(-0.57f, SpoutSurfaceLogic.streamBottomY(-3, 0.45f), EPS);
        // Minimum surface 0.05 still stays within a drop of -drop.
        assertEquals((0.05f - 0.02f) - 3.0f, SpoutSurfaceLogic.streamBottomY(3, 0.05f), EPS);
        assertEquals(-2.97f, SpoutSurfaceLogic.streamBottomY(3, 0.05f), EPS);
    }

    @Test
    void splashWorldYSitsFourHundredthsAboveSurfaceIncludingNegativeBlockY() {
        assertEquals(100.49f, SpoutSurfaceLogic.splashWorldY(100, 0.45f), EPS);
        assertEquals(-63.785f, SpoutSurfaceLogic.splashWorldY(-64, 0.175f), EPS);
        assertEquals(-63.44f, SpoutSurfaceLogic.splashWorldY(-64, 0.52f), EPS);
        assertEquals(30.625f + 0.04f, SpoutSurfaceLogic.splashWorldY(30, 10.0f / 16.0f), EPS);
    }
}
