package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamFurnaceLogicTest {

    @Test
    void constantIsFortyTicks() {
        assertEquals(40, SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS);
    }

    @Test
    void emptySecondaryAndNoGraceRunsVanillaFallbackImmediately() {
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(false, 0, false));
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(false, 0, true));
    }

    @Test
    void matchingSecondaryPairHoldsEvenWithoutGrace() {
        assertTrue(SteamFurnaceLogic.shouldHoldForTwoInput(true, 0, true));
        assertTrue(SteamFurnaceLogic.shouldHoldForTwoInput(
                true, SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS, true));
    }

    @Test
    void unrelatedSecondaryDoesNotStallVanillaFallback() {
        // When secondary does not pair with primary in any 2-input recipe (e.g. overflow ore),
        // secondaryMatchesTwoInputPair is false and vanilla smelting proceeds immediately.
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(false, 0, false));
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(
                false, SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS, false));
    }

    @Test
    void graceHoldsOnlyWhenPrimaryMatchesATwoInputRecipe() {
        assertTrue(SteamFurnaceLogic.shouldHoldForTwoInput(
                false, SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS, true));
        assertTrue(SteamFurnaceLogic.shouldHoldForTwoInput(false, 1, true));
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(
                false, SteamFurnaceLogic.TWO_INPUT_GRACE_TICKS, false));
    }

    @Test
    void expiredGraceRunsVanillaFallback() {
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(false, 0, true));
        assertFalse(SteamFurnaceLogic.shouldHoldForTwoInput(false, -1, true));
    }
}
