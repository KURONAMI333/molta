package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bore's ore table: gems stay a small share and never displace the everyday ores. */
class BoreOreWeightLogicTest {

    @Test
    void gemsAreCappedWhileTheEverydayOresKeepTheirWeight() {
        Map<String, Integer> weights = Map.of(
                "minecraft:iron", 500,
                "minecraft:copper", 400,
                "minecraft:coal", 300,
                "minecraft:diamond", 900,
                "minecraft:emerald", 800);
        Map<String, Integer> capped = BoreOreWeightLogic.capGemWeights(weights);
        int total = capped.values().stream().mapToInt(Integer::intValue).sum();
        for (String gem : new String[] {"minecraft:diamond", "minecraft:emerald"}) {
            assertTrue(capped.get(gem) * 100 <= total * BoreOreWeightLogic.GEM_WEIGHT_SHARE_PERCENT,
                    gem + " still exceeds the gem share: " + capped.get(gem) + " of " + total);
            assertTrue(capped.get(gem) < weights.get(gem), gem + " was not capped");
        }
        assertEquals(500, capped.get("minecraft:iron"));
        assertEquals(400, capped.get("minecraft:copper"));
        assertEquals(300, capped.get("minecraft:coal"));
    }

    @Test
    void smallGemWeightsAreLeftAlone() {
        Map<String, Integer> weights = Map.of(
                "minecraft:iron", 1000,
                "minecraft:diamond", 10);
        assertEquals(weights, BoreOreWeightLogic.capGemWeights(weights));
    }

    @Test
    void gemDetectionUsesTheItemPath() {
        assertTrue(BoreOreWeightLogic.isGemOreDrop("minecraft:diamond"));
        assertTrue(BoreOreWeightLogic.isGemOreDrop("minecraft:emerald"));
        assertFalse(BoreOreWeightLogic.isGemOreDrop("minecraft:coal"));
        assertFalse(BoreOreWeightLogic.isGemOreDrop("minecraft:redstone"));
        assertFalse(BoreOreWeightLogic.isGemOreDrop("molta:raw_tantalum"));
    }

    @Test
    void weightMultiplicationNeverOverflowsOrDropsToZero() {
        assertEquals(40, BoreOreWeightLogic.safeMultiply(8, 5));
        assertEquals(1, BoreOreWeightLogic.safeMultiply(0, 5));
        assertEquals(Integer.MAX_VALUE, BoreOreWeightLogic.safeMultiply(Integer.MAX_VALUE, 4));
    }
}
