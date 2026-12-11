package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpgradeModifierCalcTest {

    private static final int BASE_STEAM = 40;
    private static final int BASE_TICKS = 1000;

    @Test
    void clampsAreApplied() {
        assertEquals(0, UpgradeModifierCalc.clampBellows(-3));
        assertEquals(2, UpgradeModifierCalc.clampBellows(9));
        assertEquals(0, UpgradeModifierCalc.clampParallel(-1));
        assertEquals(3, UpgradeModifierCalc.clampParallel(12));
        assertEquals(4, UpgradeModifierCalc.batchSize(3));
        assertEquals(1, UpgradeModifierCalc.batchSize(-5));
        assertEquals(4, UpgradeModifierCalc.effectiveTicks(10, 100.0));
    }

    @Test
    void bellowsAreSteamNeutralPerItem() {
        int base = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS, 0, false, false, false, false, 0);
        assertEquals(BASE_STEAM * BASE_TICKS, base);
        int one = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS, 1, false, false, false, false, 0);
        int two = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS, 2, false, false, false, false, 0);
        // Per-item steam stays at base (rounding tolerated within 2%).
        assertTrue(Math.abs(one - (double) base) <= 0.02 * base, "1 bellows: " + one + " vs " + base);
        assertTrue(Math.abs(two - (double) base) <= 0.02 * base, "2 bellows: " + two + " vs " + base);
    }

    @Test
    void overpressureAloneIsNeutral() {
        int base = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS, 0, false, false, false, false, 0);
        int over = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS, 0, true, false, false, false, 0);
        assertTrue(Math.abs(over - (double) base) <= 0.02 * base, "overpressure: " + over + " vs " + base);
    }

    @Test
    void coolingJacketReducesSteamOnlyWithOverpressure() {
        assertEquals(1.0, UpgradeModifierCalc.effMult(false, false, true));
        assertEquals(0.85, UpgradeModifierCalc.effMult(false, true, true));
        assertEquals(1.0, UpgradeModifierCalc.effMult(false, true, false));
        int cooled = UpgradeModifierCalc.effectiveSteamPerTick(BASE_STEAM, 0, true, false, true, 0);
        int uncooled = UpgradeModifierCalc.effectiveSteamPerTick(BASE_STEAM, 0, true, false, false, 0);
        assertTrue(cooled < uncooled, "cooled " + cooled + " < uncooled " + uncooled);
    }

    @Test
    void everyCombinationKeepsSteamPerItemAtOrAboveSixtyPercent() {
        int baseTotal = BASE_STEAM * BASE_TICKS;
        double floor = 0.60 * baseTotal;
        for (int bellows = 0; bellows <= 2; bellows++) {
            for (int parallel = 0; parallel <= 3; parallel++) {
                for (boolean over : new boolean[] {false, true}) {
                    for (boolean saver : new boolean[] {false, true}) {
                        for (boolean cooling : new boolean[] {false, true}) {
                            int perItem = UpgradeModifierCalc.steamPerItem(BASE_STEAM, BASE_TICKS,
                                    bellows, over, saver, cooling, false, parallel);
                            int batch = UpgradeModifierCalc.batchSize(parallel);
                            double perItemEach = perItem / (double) batch;
                            assertTrue(perItemEach >= floor - 1e-9,
                                    "bellows=" + bellows + " parallel=" + parallel + " over=" + over
                                            + " saver=" + saver + " cooling=" + cooling
                                            + " -> " + perItemEach + " < " + floor);
                        }
                    }
                }
            }
        }
    }
}
