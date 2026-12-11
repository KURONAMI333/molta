package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhistleLogicTest {

    @Test
    void constantsAreFixed() {
        assertEquals(40, WhistleLogic.COOLDOWN_TICKS);
        assertEquals(12, WhistleLogic.SEMITONE_COUNT);
        assertEquals(95, WhistleLogic.FULL_THRESHOLD_PCT);
        assertEquals(5, WhistleLogic.EMPTY_THRESHOLD_PCT);
    }

    @Test
    void semitonePitchIsUnityAtSixAndScalesByOctave() {
        assertEquals(1.0F, WhistleLogic.semitoneToPitch(6), 1.0E-6F);
        assertEquals(0.7071F, WhistleLogic.semitoneToPitch(0), 0.001F);
        assertEquals(1.3348F, WhistleLogic.semitoneToPitch(11), 0.001F);
        assertEquals(1.3348F, WhistleLogic.semitoneToPitch(99), 0.001F);
    }

    @Test
    void semitoneWraps() {
        assertEquals(1, WhistleLogic.nextSemitone(0));
        assertEquals(0, WhistleLogic.nextSemitone(11));
    }

    @Test
    void modeCycles() {
        assertEquals(WhistleLogic.Mode.EMPTY, WhistleLogic.nextMode(WhistleLogic.Mode.FULL));
        assertEquals(WhistleLogic.Mode.COMPLETE, WhistleLogic.nextMode(WhistleLogic.Mode.EMPTY));
        assertEquals(WhistleLogic.Mode.REDSTONE, WhistleLogic.nextMode(WhistleLogic.Mode.COMPLETE));
        assertEquals(WhistleLogic.Mode.FULL, WhistleLogic.nextMode(WhistleLogic.Mode.REDSTONE));
    }

    @Test
    void fullAndEmptyThresholds() {
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.FULL, 95, false, false));
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.FULL, 100, false, false));
        assertFalse(WhistleLogic.shouldTrigger(WhistleLogic.Mode.FULL, 94, false, false));
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.EMPTY, 5, false, false));
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.EMPTY, 0, false, false));
        assertFalse(WhistleLogic.shouldTrigger(WhistleLogic.Mode.EMPTY, 6, false, false));
    }

    @Test
    void completeAndRedstoneModes() {
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.COMPLETE, 50, true, false));
        assertFalse(WhistleLogic.shouldTrigger(WhistleLogic.Mode.COMPLETE, 50, false, true));
        assertTrue(WhistleLogic.shouldTrigger(WhistleLogic.Mode.REDSTONE, 50, false, true));
        assertFalse(WhistleLogic.shouldTrigger(WhistleLogic.Mode.REDSTONE, 50, true, false));
    }

    @Test
    void cooldownBlocksBlast() {
        assertTrue(WhistleLogic.shouldBlast(WhistleLogic.Mode.FULL, 100, false, false, 0));
        assertFalse(WhistleLogic.shouldBlast(WhistleLogic.Mode.FULL, 100, false, false, 1));
        assertFalse(WhistleLogic.shouldBlast(WhistleLogic.Mode.FULL, 100, false, false,
                WhistleLogic.COOLDOWN_TICKS));
    }
}
