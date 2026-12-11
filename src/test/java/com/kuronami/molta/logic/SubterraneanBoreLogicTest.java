package com.kuronami.molta.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubterraneanBoreLogicTest {

    @Test
    void initialReservesWithinRange() {
        for (long seed = -10000; seed <= 10000; seed += 37) {
            int reserves = SubterraneanBoreLogic.initialReserves(seed);
            assertTrue(reserves >= SubterraneanBoreLogic.MIN_RESERVES, "seed " + seed + ": " + reserves);
            assertTrue(reserves <= SubterraneanBoreLogic.MAX_RESERVES, "seed " + seed + ": " + reserves);
        }
    }

    @Test
    void outputIsDeterministicAndRawOnly() {
        Set<String> allowed = new HashSet<>();
        int weightSum = 0;
        for (SubterraneanBoreLogic.WeightedOutput output : SubterraneanBoreLogic.OUTPUT_TABLE) {
            allowed.add(output.itemId());
            weightSum += output.weight();
            assertFalse(output.itemId().contains("ingot"), output.itemId());
        }
        assertEquals(100, weightSum);
        assertEquals(Set.of(
                "minecraft:cobbled_deepslate", "minecraft:coal", "minecraft:raw_iron",
                "minecraft:raw_copper", "minecraft:raw_gold", "molta:raw_tin", "molta:raw_lead"), allowed);
        for (long seed : new long[] {0L, 1L, -7L, 123456789L}) {
            for (long op = 0; op < 200; op++) {
                String first = SubterraneanBoreLogic.outputForOp(seed, op);
                assertTrue(allowed.contains(first), first);
                assertEquals(first, SubterraneanBoreLogic.outputForOp(seed, op));
            }
        }
    }

    @Test
    void remainingPctAndDepletion() {
        assertEquals(100, SubterraneanBoreLogic.remainingPct(6000, 0));
        assertEquals(50, SubterraneanBoreLogic.remainingPct(6000, 3000));
        assertEquals(0, SubterraneanBoreLogic.remainingPct(6000, 6000));
        assertEquals(0, SubterraneanBoreLogic.remainingPct(0, 0));
        assertFalse(SubterraneanBoreLogic.isDepleted(6000, 5999));
        assertTrue(SubterraneanBoreLogic.isDepleted(6000, 6000));
        assertTrue(SubterraneanBoreLogic.isDepleted(6000, 7000));
    }
}
