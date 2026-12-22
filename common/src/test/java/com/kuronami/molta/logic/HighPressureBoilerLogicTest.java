package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-logic structure and rate checks for the high-pressure boiler shell:
 * hollow 3 x h x 3 (h in [3,5]), shell blocks only, exactly one controller,
 * at least one vent, empty interior column.
 */
class HighPressureBoilerLogicTest {

    private static Map<String, String> shell(int height) {
        Map<String, String> blocks = new HashMap<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    blocks.put(x + "," + y + "," + z,
                            HighPressureBoilerLogic.isInterior(x, y, z, height)
                                    ? HighPressureBoilerLogic.AIR
                                    : HighPressureBoilerLogic.BRONZE_CASING);
                }
            }
        }
        blocks.put("1,0,1", HighPressureBoilerLogic.CONTROLLER);
        blocks.put("1," + (height - 1) + ",1", HighPressureBoilerLogic.VENT);
        return blocks;
    }

    private static HighPressureBoilerLogic.BlockView view(Map<String, String> blocks) {
        return (x, y, z) -> blocks.getOrDefault(x + "," + y + "," + z, HighPressureBoilerLogic.AIR);
    }

    @Test
    void validShellsAtEveryHeight() {
        for (int h = 3; h <= 5; h++) {
            var result = HighPressureBoilerLogic.validate(view(shell(h)), h);
            assertTrue(result.valid(), "h=" + h + " shell should be valid");
            assertEquals(h, result.height());
        }
    }

    @Test
    void leadBlocksAreAcceptedInShell() {
        Map<String, String> blocks = shell(3);
        blocks.put("0,0,0", HighPressureBoilerLogic.LEAD_BLOCK);
        blocks.put("2,2,2", HighPressureBoilerLogic.LEAD_BLOCK);
        assertTrue(HighPressureBoilerLogic.validate(view(blocks), 3).valid());
    }

    @Test
    void hpBoilerPartCellsAreAcceptedInShell() {
        Map<String, String> blocks = shell(4);
        blocks.put("0,0,0", HighPressureBoilerLogic.HP_BOILER_PART);
        blocks.put("2,3,2", HighPressureBoilerLogic.HP_BOILER_PART);
        blocks.put("0,2,1", HighPressureBoilerLogic.LEAD_BLOCK);
        var result = HighPressureBoilerLogic.validateWithStatus(view(blocks), 4);
        assertEquals(HighPressureBoilerLogic.ValidationState.VALID, result.state());
        assertEquals(4, result.height());
        assertTrue(HighPressureBoilerLogic.validate(view(blocks), 4).valid());
    }

    @Test
    void unloadedCellSuspendsValidation() {
        Map<String, String> blocks = shell(3);
        blocks.remove("2,2,2");
        HighPressureBoilerLogic.BlockView unloaded = (x, y, z) -> {
            if (x == 2 && y == 2 && z == 2) {
                return null;
            }
            return blocks.getOrDefault(x + "," + y + "," + z, HighPressureBoilerLogic.AIR);
        };
        var result = HighPressureBoilerLogic.validateWithStatus(unloaded, 3);
        assertEquals(HighPressureBoilerLogic.ValidationState.SUSPENDED, result.state());
        assertEquals(0, result.height());
        assertFalse(result.valid());
        assertFalse(HighPressureBoilerLogic.validate(unloaded, 3).valid());
    }

    @Test
    void unloadedInteriorCellSuspendsValidation() {
        Map<String, String> blocks = shell(5);
        HighPressureBoilerLogic.BlockView unloaded = (x, y, z) -> {
            if (x == 1 && y == 2 && z == 1) {
                return null;
            }
            return blocks.getOrDefault(x + "," + y + "," + z, HighPressureBoilerLogic.AIR);
        };
        assertEquals(HighPressureBoilerLogic.ValidationState.SUSPENDED,
                HighPressureBoilerLogic.validateWithStatus(unloaded, 5).state());
    }

    @Test
    void rejectsMissingControllerAndVent() {
        Map<String, String> noController = shell(3);
        noController.put("1,0,1", HighPressureBoilerLogic.BRONZE_CASING);
        assertFalse(HighPressureBoilerLogic.validate(view(noController), 3).valid());

        Map<String, String> noVent = shell(3);
        noVent.put("1,2,1", HighPressureBoilerLogic.BRONZE_CASING);
        assertFalse(HighPressureBoilerLogic.validate(view(noVent), 3).valid());
    }

    @Test
    void rejectsTwoControllers() {
        Map<String, String> blocks = shell(4);
        blocks.put("0,3,0", HighPressureBoilerLogic.CONTROLLER);
        assertFalse(HighPressureBoilerLogic.validate(view(blocks), 4).valid());
    }

    @Test
    void rejectsNonShellBlockAndBlockedInterior() {
        Map<String, String> stoneShell = shell(3);
        stoneShell.put("0,1,0", "minecraft:stone");
        assertFalse(HighPressureBoilerLogic.validate(view(stoneShell), 3).valid());

        Map<String, String> blocked = shell(3);
        blocked.put("1,1,1", HighPressureBoilerLogic.BRONZE_CASING);
        assertFalse(HighPressureBoilerLogic.validate(view(blocked), 3).valid());
    }

    @Test
    void rejectsHeightsOutsideRange() {
        assertFalse(HighPressureBoilerLogic.validate(view(shell(3)), 2).valid());
        assertFalse(HighPressureBoilerLogic.validate(view(shell(5)), 6).valid());
    }

    @Test
    void heightMultipliers() {
        assertEquals(1.0, HighPressureBoilerLogic.heightMultiplier(3), 1e-9);
        assertEquals(1.25, HighPressureBoilerLogic.heightMultiplier(4), 1e-9);
        assertEquals(1.50, HighPressureBoilerLogic.heightMultiplier(5), 1e-9);
        assertEquals(0.0, HighPressureBoilerLogic.heightMultiplier(2), 1e-9);
    }

    @Test
    void steamAndWaterRatesScaleWithHeight() {
        assertEquals(240, HighPressureBoilerLogic.steamPerTick(3, false));
        assertEquals(48, HighPressureBoilerLogic.waterPerTick(3));
        assertEquals(120, HighPressureBoilerLogic.steamPerTick(3, true));
        assertEquals(300, HighPressureBoilerLogic.steamPerTick(4, false));
        assertEquals(150, HighPressureBoilerLogic.steamPerTick(4, true));
        assertEquals(60, HighPressureBoilerLogic.waterPerTick(4));
        assertEquals(360, HighPressureBoilerLogic.steamPerTick(5, false));
        assertEquals(180, HighPressureBoilerLogic.steamPerTick(5, true));
        assertEquals(72, HighPressureBoilerLogic.waterPerTick(5));
    }

    @Test
    void perCoalTotalIsHeightIndependent() {
        assertEquals(64_000, HighPressureBoilerLogic.totalSteamPerCoal(false));
        assertEquals(32_000, HighPressureBoilerLogic.totalSteamPerCoal(true));
        // Burn time in ticks shrinks with the rate multiplier while the total stays fixed:
        // ticks = total / steamPerTick, steamPerTick scales with heightMultiplier.
        for (int h = 3; h <= 5; h++) {
            double ticks = HighPressureBoilerLogic.totalSteamPerCoal(false)
                    / (double) HighPressureBoilerLogic.steamPerTick(h, false);
            assertEquals(64_000.0 / 240.0 / HighPressureBoilerLogic.heightMultiplier(h), ticks, 1e-9);
        }
    }
}
