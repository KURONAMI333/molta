package com.kuronami.molta.recipe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DynamicSawingPlanTest {

    @Test
    void dynamicEligibilityNeedsLogWithoutExplicitRecipe() {
        assertTrue(DynamicSawingPlan.isDynamicEligible(true, false));
        assertFalse(DynamicSawingPlan.isDynamicEligible(true, true));
        assertFalse(DynamicSawingPlan.isDynamicEligible(false, false));
        assertFalse(DynamicSawingPlan.isDynamicEligible(false, true));
    }

    @Test
    void plankLogCraftNeedsFourPlanks() {
        assertTrue(DynamicSawingPlan.isPlankLogCraft(4, true));
        assertFalse(DynamicSawingPlan.isPlankLogCraft(3, true));
        assertFalse(DynamicSawingPlan.isPlankLogCraft(6, true));
        assertFalse(DynamicSawingPlan.isPlankLogCraft(4, false));
    }

    @Test
    void recipePathBuildsNamespacedDynamicIdsWithFallback() {
        assertEquals("sawing/dynamic_othermod_stripped_maple_log",
                DynamicSawingPlan.recipePath("othermod:stripped_maple_log"));
        assertEquals("sawing/dynamic_minecraft_oak_wood",
                DynamicSawingPlan.recipePath("minecraft:oak_wood"));
        assertEquals("sawing/dynamic_othermod_block_maple_log",
                DynamicSawingPlan.recipePath("othermod:block/maple_log"));
        assertEquals("sawing/dynamic_minecraft_stripped_maple_log",
                DynamicSawingPlan.recipePath("stripped_maple_log"));
        assertEquals("sawing/dynamic_minecraft_unknown",
                DynamicSawingPlan.recipePath(null));
    }

    @Test
    void sawingConstantsMatchProductContract() {
        assertEquals(6, DynamicSawingPlan.PLANKS_OUTPUT);
        assertEquals(1, DynamicSawingPlan.SAWDUST_OUTPUT);
        assertEquals(1.0F, DynamicSawingPlan.SAWDUST_CHANCE);
        assertEquals(40, DynamicSawingPlan.TICKS);
        assertEquals(4, DynamicSawingPlan.CRAFTED_PLANKS);
    }
}
