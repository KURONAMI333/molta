package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SteamGearLogicTest {

    @Test
    void capacityAndCostsAreFixed() {
        assertEquals(24_000, SteamGearLogic.BACKTANK_CAPACITY_MB);
        assertEquals(200, SteamGearLogic.CHARGE_RATE_MB_PER_TICK);
        assertEquals(28.0, SteamGearLogic.GRAPPLE_RANGE);
        assertEquals(200, SteamGearLogic.GRAPPLE_COST_MB);
        assertEquals(30, SteamGearLogic.GRAPPLE_COOLDOWN_TICKS);
        assertEquals(12, SteamGearLogic.SONAR_RADIUS);
        assertEquals(400, SteamGearLogic.SONAR_COST_MB);
        assertEquals(300, SteamGearLogic.SONAR_COOLDOWN_TICKS);
        assertEquals(80, SteamGearLogic.SONAR_HIGHLIGHT_TICKS);
        assertEquals(150, SteamGearLogic.DASH_COST_MB);
        assertEquals(60, SteamGearLogic.DASH_COOLDOWN_TICKS);
        assertEquals(4, SteamGearLogic.BOOTS_LAVA_COST_MB_PER_TICK);
    }

    @Test
    void clampSteamStaysInsideCapacity() {
        assertEquals(0, SteamGearLogic.clampSteam(-5));
        assertEquals(0, SteamGearLogic.clampSteam(0));
        assertEquals(1_234, SteamGearLogic.clampSteam(1_234));
        assertEquals(24_000, SteamGearLogic.clampSteam(24_000));
        assertEquals(24_000, SteamGearLogic.clampSteam(25_000));
    }

    @Test
    void spaceLeftCountsDownToFull() {
        assertEquals(24_000, SteamGearLogic.spaceLeft(0));
        assertEquals(23_000, SteamGearLogic.spaceLeft(1_000));
        assertEquals(0, SteamGearLogic.spaceLeft(24_000));
        assertEquals(0, SteamGearLogic.spaceLeft(99_000));
    }

    @Test
    void canAffordComparesAgainstCost() {
        assertTrue(SteamGearLogic.canAfford(400, SteamGearLogic.SONAR_COST_MB));
        assertTrue(SteamGearLogic.canAfford(1_000, SteamGearLogic.GRAPPLE_COST_MB));
        assertFalse(SteamGearLogic.canAfford(399, SteamGearLogic.SONAR_COST_MB));
        assertFalse(SteamGearLogic.canAfford(0, 1));
        assertFalse(SteamGearLogic.canAfford(1_000, -1));
    }

    @Test
    void afterConsumeLeavesRemainderOrUnchangedWhenBroke() {
        assertEquals(600, SteamGearLogic.afterConsume(1_000, SteamGearLogic.SONAR_COST_MB));
        assertEquals(0, SteamGearLogic.afterConsume(400, 400));
        assertEquals(100, SteamGearLogic.afterConsume(100, 400));
    }

    @Test
    void chargeAmountMoves200PerTickUntilSourceOrSpaceRunsOut() {
        // 10 ticks at 200 mB/t = 2,000 mB, the GameTest expectation.
        int backtank = 0;
        for (int tick = 0; tick < 10; tick++) {
            backtank += SteamGearLogic.chargeAmount(4_000, backtank);
        }
        assertEquals(2_000, backtank);
        assertEquals(200, SteamGearLogic.chargeAmount(4_000, 0));
        assertEquals(150, SteamGearLogic.chargeAmount(4_000, 23_850));
        assertEquals(0, SteamGearLogic.chargeAmount(4_000, 24_000));
        assertEquals(0, SteamGearLogic.chargeAmount(0, 0));
        assertEquals(120, SteamGearLogic.chargeAmount(120, 0));
    }

    @Test
    void cooldownReadyOnlyAtZero() {
        assertTrue(SteamGearLogic.isReady(0));
        assertFalse(SteamGearLogic.isReady(1));
        assertFalse(SteamGearLogic.isReady(SteamGearLogic.SONAR_COOLDOWN_TICKS));
    }
}
