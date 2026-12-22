package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WasteHeatLogicTest {

    @Test
    void recoversTwentyPercent() {
        assertEquals(20, WasteHeatLogic.recoverableSteamMbPerTick(true, 100));
        assertEquals(10, WasteHeatLogic.recoverableSteamMbPerTick(true, 50));
        assertEquals(3, WasteHeatLogic.recoverableSteamMbPerTick(true, 16));
        assertEquals(0, WasteHeatLogic.recoverableSteamMbPerTick(true, 4));
    }

    @Test
    void combinedRecoveryIsCappedAtTwenty() {
        assertEquals(20, WasteHeatLogic.recoverableSteamMbPerTick(true, 1000));
        int first = WasteHeatLogic.shareForBoiler(true, 1000, 0, 2);
        int second = WasteHeatLogic.shareForBoiler(true, 1000, 1, 2);
        assertEquals(20, first + second);
        int sum = 0;
        for (int i = 0; i < 5; i++) {
            sum += WasteHeatLogic.shareForBoiler(true, 1000, i, 5);
        }
        assertEquals(20, sum);
        assertTrue(sum <= WasteHeatLogic.MAX_COMBINED_STEAM_MB_PER_TICK);
    }

    @Test
    void sharesSplitEvenlyWithRemainderToFirstBoilers() {
        // Crusher draw 16 mB/t -> 3 mB/t total across two boilers: 2 + 1.
        assertEquals(2, WasteHeatLogic.shareForBoiler(true, 16, 0, 2));
        assertEquals(1, WasteHeatLogic.shareForBoiler(true, 16, 1, 2));
        assertEquals(20, WasteHeatLogic.shareForBoiler(true, 100, 0, 1));
    }

    @Test
    void nonConsumingAndBoilerMachinesRecoverNothing() {
        assertEquals(0, WasteHeatLogic.recoverableSteamMbPerTick(false, 100));
        assertEquals(0, WasteHeatLogic.recoverableSteamMbPerTick(true, 0));
        assertEquals(0, WasteHeatLogic.recoverableSteamMbPerTick(true, -5));
        assertEquals(0, WasteHeatLogic.shareForBoiler(false, 120, 0, 1));
        assertEquals(0, WasteHeatLogic.shareForBoiler(true, 100, 0, 0));
    }

    @Test
    void waterConsumptionUsesOneToFiveRatio() {
        assertEquals(0, WasteHeatLogic.waterForSteam(0));
        assertEquals(1, WasteHeatLogic.waterForSteam(3));
        assertEquals(1, WasteHeatLogic.waterForSteam(5));
        assertEquals(4, WasteHeatLogic.waterForSteam(20));
    }
}
