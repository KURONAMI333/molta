package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PressStrikeLogicTest {

    @Test
    void oneFullStackCountsAsEightUnits() {
        int[] counts = {64, 0, 0, 0, 0, 0, 0, 0};
        boolean[] matches = {true, false, false, false, false, false, false, false};
        assertEquals(8, PressStrikeLogic.matchingUnits(counts, matches, 1));
    }

    @Test
    void unitsSpreadAcrossSlotsArePooledAndCapped() {
        int[] counts = {3, 4, 5, 0, 0, 0, 0, 0};
        boolean[] matches = {true, true, true, false, false, false, false, false};
        assertEquals(8, PressStrikeLogic.matchingUnits(counts, matches, 1));
    }

    @Test
    void nonMatchingSlotsAndPerUnitInputsAreRespected() {
        int[] counts = {7, 3, 9};
        boolean[] matches = {true, false, true};
        assertEquals(7, PressStrikeLogic.matchingUnits(counts, matches, 2));
    }

    @Test
    void consumePlanTakesFromSlotsInOrder() {
        int[] counts = {10, 0, 4};
        boolean[] matches = {true, false, true};
        assertArrayEquals(new int[] {10, 0, 0}, PressStrikeLogic.consumePlan(counts, matches, 1, 10));
        assertArrayEquals(new int[] {6, 0, 0}, PressStrikeLogic.consumePlan(counts, matches, 2, 3));
    }

    @Test
    void impactNeedsTheFullDraw() {
        assertTrue(PressStrikeLogic.canPayImpact(3200, 3200));
        assertTrue(PressStrikeLogic.canPayImpact(9999, 0));
        assertFalse(PressStrikeLogic.canPayImpact(3199, 3200));
        assertFalse(PressStrikeLogic.canPayImpact(0, 6400));
    }

    @Test
    void sieveAddsTwentyPercentAndCapsAtOne() {
        assertEquals(0.25F, PressStrikeLogic.secondaryChance(0.25F, false), 1e-6F);
        assertEquals(0.45F, PressStrikeLogic.secondaryChance(0.25F, true), 1e-6F);
        assertEquals(1.0F, PressStrikeLogic.secondaryChance(0.9F, true), 1e-6F);
        assertEquals(0.0F, PressStrikeLogic.secondaryChance(-1.0F, false), 1e-6F);
    }
}
