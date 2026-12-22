package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoopAttenuationLogicTest {

    @Test
    void gainIsOneForASingleLoopAndFallsWithTheSquareRoot() {
        assertEquals(1.0F, LoopAttenuationLogic.gainForActiveLoops(0));
        assertEquals(1.0F, LoopAttenuationLogic.gainForActiveLoops(1));
        assertEquals(0.5F, LoopAttenuationLogic.gainForActiveLoops(4), 1.0E-6F);
        assertEquals(1.0F / 3.0F, LoopAttenuationLogic.gainForActiveLoops(9), 1.0E-6F);
        assertEquals(0.25F, LoopAttenuationLogic.gainForActiveLoops(16), 1.0E-6F);
    }

    @Test
    void gainNeverRisesWithMoreLoops() {
        float previous = LoopAttenuationLogic.gainForActiveLoops(1);
        for (int loops = 2; loops <= 64; loops++) {
            float gain = LoopAttenuationLogic.gainForActiveLoops(loops);
            assertTrue(gain <= previous, "gain rose at " + loops + " loops: " + gain + " > " + previous);
            previous = gain;
        }
    }

    @Test
    void nearestEightAreAudibleAndTheRestAreSilenced() {
        double[] distances = {9, 1, 4, 16, 25, 36, 49, 64, 81, 100};
        int[] nearest = LoopAttenuationLogic.nearestAudible(distances);
        assertEquals(LoopAttenuationLogic.MAX_AUDIBLE_LOOPS, nearest.length);
        assertEquals(1, nearest[0], "nearest loop is not first");
        for (int i = 0; i < distances.length; i++) {
            boolean expected = i != 8 && i != 9;
            assertEquals(expected, LoopAttenuationLogic.isAudible(nearest, i),
                    "audibility wrong for distance " + distances[i]);
        }
        assertFalse(LoopAttenuationLogic.isAudible(nearest, 9));
    }

    @Test
    void fewerLoopsThanTheLimitAreAllAudible() {
        int[] nearest = LoopAttenuationLogic.nearestAudible(new double[] {4, 1, 2});
        assertEquals(3, nearest.length);
        assertEquals(1, nearest[0]);
        assertEquals(2, nearest[1]);
        assertEquals(0, nearest[2]);
    }

    @Test
    void equalDistancesKeepTheirIndexOrder() {
        int[] nearest = LoopAttenuationLogic.nearestAudible(new double[] {5, 5, 5});
        assertEquals(0, nearest[0]);
        assertEquals(1, nearest[1]);
        assertEquals(2, nearest[2]);
    }
}
