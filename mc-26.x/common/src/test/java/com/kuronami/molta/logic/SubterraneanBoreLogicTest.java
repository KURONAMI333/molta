package com.kuronami.molta.logic;

import com.kuronami.molta.logic.SubterraneanBoreLogic.DrillTier;
import com.kuronami.molta.logic.SubterraneanBoreLogic.WeightedOutput;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubterraneanBoreLogicTest {


    @Test
    void onlyTheOverworldCountsAsABedrockBandDimension() {
        assertTrue(SubterraneanBoreLogic.isOverworldDimensionId("minecraft:overworld"));
        assertTrue(SubterraneanBoreLogic.isOverworldDimensionId("overworld"));
        assertFalse(SubterraneanBoreLogic.isOverworldDimensionId("minecraft:the_nether"));
        assertFalse(SubterraneanBoreLogic.isOverworldDimensionId("minecraft:the_end"));
        assertFalse(SubterraneanBoreLogic.isOverworldDimensionId("null"));
        assertFalse(SubterraneanBoreLogic.isOverworldDimensionId(""));
        assertFalse(SubterraneanBoreLogic.isOverworldDimensionId(null));
    }

    @Test
    void drillTiersCarrySpecValues() {
        assertFalse(DrillTier.NONE.isFitted());
        assertEquals(0, DrillTier.NONE.steamPerTick());
        assertEquals(0, DrillTier.NONE.rareChancePercent());

        assertEquals(DrillTier.BRONZE_CINDER, DrillTier.forItemId("molta:bronze_cinder_drill"));
        assertEquals(DrillTier.TANTALUM_QUENCHED, DrillTier.forItemId("molta:tantalum_quenched_drill"));
        assertEquals(DrillTier.MOLTANIUM, DrillTier.forItemId("molta:moltanium_drill"));
        assertEquals(DrillTier.BRONZE_CINDER, DrillTier.forItemId("bronze_cinder_drill"));
        assertEquals(DrillTier.NONE, DrillTier.forItemId("minecraft:iron_pickaxe"));
        assertEquals(DrillTier.NONE, DrillTier.forItemId(null));
        assertEquals(DrillTier.NONE, DrillTier.forItemId(""));

        assertEquals(2, DrillTier.BRONZE_CINDER.level());
        assertEquals(1.0, DrillTier.BRONZE_CINDER.speedMultiplier());
        assertEquals(60, DrillTier.BRONZE_CINDER.steamPerTick());
        assertEquals(15, DrillTier.BRONZE_CINDER.rareChancePercent());
        assertEquals(1, DrillTier.BRONZE_CINDER.minYield());
        assertEquals(1, DrillTier.BRONZE_CINDER.maxYield());

        assertEquals(3, DrillTier.TANTALUM_QUENCHED.level());
        assertEquals(1.8, DrillTier.TANTALUM_QUENCHED.speedMultiplier());
        assertEquals(90, DrillTier.TANTALUM_QUENCHED.steamPerTick());
        assertEquals(40, DrillTier.TANTALUM_QUENCHED.rareChancePercent());

        assertEquals(4, DrillTier.MOLTANIUM.level());
        assertEquals(3.0, DrillTier.MOLTANIUM.speedMultiplier());
        assertEquals(140, DrillTier.MOLTANIUM.steamPerTick());
        assertEquals(50, DrillTier.MOLTANIUM.rareChancePercent());
        assertEquals(2, DrillTier.MOLTANIUM.minYield());
        assertEquals(3, DrillTier.MOLTANIUM.maxYield());
    }

    @Test
    void cycleTicksFollowSpeed() {
        assertEquals(60, DrillTier.BRONZE_CINDER.cycleTicks());
        assertEquals(33, DrillTier.TANTALUM_QUENCHED.cycleTicks());
        assertEquals(20, DrillTier.MOLTANIUM.cycleTicks());
        assertEquals(SubterraneanBoreLogic.BASE_CYCLE_TICKS, DrillTier.NONE.cycleTicks());
    }

    @Test
    void moltaniumYieldCoversBothValues() {
        Set<Integer> seen = new HashSet<>();
        for (long cycle = 0; cycle < 200; cycle++) {
            int yield = DrillTier.MOLTANIUM.yieldFor(12345L, cycle);
            assertTrue(yield >= 2 && yield <= 3, "yield " + yield);
            seen.add(yield);
        }
        assertEquals(Set.of(2, 3), seen);
        assertEquals(1, DrillTier.BRONZE_CINDER.yieldFor(1L, 1L));
        assertEquals(1, DrillTier.TANTALUM_QUENCHED.yieldFor(1L, 1L));
    }

    @Test
    void fallbackTableIsRawOnlyAndWeightsSumTo100() {
        int weightSum = 0;
        for (WeightedOutput output : SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE) {
            weightSum += output.weight();
            String id = output.itemId();
            assertFalse(id.contains("ingot"), id);
            assertFalse(id.contains("block"), id);
            assertFalse(id.contains("cobbled"), id);
        }
        assertEquals(100, weightSum);
    }

    @Test
    void weightedSelectionIsDeterministicAndStaysInTable() {
        List<WeightedOutput> table = SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE;
        Set<String> ids = new HashSet<>();
        for (WeightedOutput output : table) {
            ids.add(output.itemId());
        }
        for (long seed : new long[] {0L, 1L, -7L, 123456789L}) {
            for (long cycle = 0; cycle < 200; cycle++) {
                String first = SubterraneanBoreLogic.selectWeighted(table, seed, cycle, 0);
                assertTrue(ids.contains(first), first);
                assertEquals(first, SubterraneanBoreLogic.selectWeighted(table, seed, cycle, 0));
            }
        }
        assertNull(SubterraneanBoreLogic.selectWeighted(List.of(), 1L, 1L, 0));
        assertEquals(100, SubterraneanBoreLogic.totalWeight(table));
    }

    @Test
    void rareMetalsNeverAppearWithoutBedrockContact() {
        for (DrillTier tier : DrillTier.values()) {
            for (long seed : new long[] {0L, 42L, -99L}) {
                for (long cycle = 0; cycle < 2000; cycle++) {
                    List<String> outputs = SubterraneanBoreLogic.outputsForCycle(
                            SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, tier, false, seed, cycle);
                    for (String id : outputs) {
                        assertFalse(id.equals(SubterraneanBoreLogic.RAW_TANTALUM), "tantalum without bedrock");
                        assertFalse(id.equals(SubterraneanBoreLogic.RAW_PALLADIUM), "palladium without bedrock");
                    }
                    assertFalse(SubterraneanBoreLogic.rollsRareMetal(tier, false, seed, cycle, 0));
                }
            }
        }
    }

    @Test
    void bedrockContactYieldsBothRareMetalsForFittedDrills() {
        Set<String> seen = new HashSet<>();
        for (long cycle = 0; cycle < 400; cycle++) {
            for (String id : SubterraneanBoreLogic.outputsForCycle(
                    SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, DrillTier.MOLTANIUM, true, 7L, cycle)) {
                if (id.startsWith("molta:raw_")) {
                    seen.add(id);
                }
            }
        }
        assertTrue(seen.contains(SubterraneanBoreLogic.RAW_TANTALUM), "no tantalum on bedrock");
        assertTrue(seen.contains(SubterraneanBoreLogic.RAW_PALLADIUM), "no palladium on bedrock");
        boolean bronzeHit = false;
        for (long seed = 0; seed < 100 && !bronzeHit; seed++) {
            bronzeHit = SubterraneanBoreLogic.rollsRareMetal(DrillTier.BRONZE_CINDER, true, seed, 0L, 0);
        }
        assertTrue(bronzeHit, "bronze-cinder drill never rolled a rare metal in 100 seeds");
    }

    @Test
    void outputsForCycleRespectsDrillAndYield() {
        assertTrue(SubterraneanBoreLogic.outputsForCycle(
                SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, DrillTier.NONE, false, 1L, 1L).isEmpty());
        for (long cycle = 0; cycle < 50; cycle++) {
            assertEquals(1, SubterraneanBoreLogic.outputsForCycle(
                    SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, DrillTier.BRONZE_CINDER, false, 3L, cycle).size());
            int moltanium = SubterraneanBoreLogic.outputsForCycle(
                    SubterraneanBoreLogic.FALLBACK_OUTPUT_TABLE, DrillTier.MOLTANIUM, false, 3L, cycle).size();
            assertTrue(moltanium >= 2 && moltanium <= 3, "moltanium yield " + moltanium);
        }
    }
}
