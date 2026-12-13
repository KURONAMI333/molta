package com.kuronami.molta.logic;

import java.util.List;

/**
 * Pure-Java rules for the subterranean bore's underground reserves
 * (no Minecraft types). Each bore position deterministically holds
 * {@link #MIN_RESERVES}..{@link #MAX_RESERVES} units of extractable
 * material; every extraction operation yields one deterministic output
 * chosen from {@link #OUTPUT_TABLE} by (seed, extracted index).
 */
public final class SubterraneanBoreLogic {
    public static final int MIN_RESERVES = 4000;
    public static final int MAX_RESERVES = 8000;

    /** Output id and weight (weights sum to 100). Raw materials only. */
    public record WeightedOutput(String itemId, int weight) {
    }

    public static final List<WeightedOutput> OUTPUT_TABLE = List.of(
            new WeightedOutput("minecraft:cobbled_deepslate", 30),
            new WeightedOutput("minecraft:coal", 20),
            new WeightedOutput("minecraft:raw_iron", 15),
            new WeightedOutput("minecraft:raw_copper", 15),
            new WeightedOutput("minecraft:raw_gold", 8),
            new WeightedOutput("molta:raw_tin", 6),
            new WeightedOutput("molta:raw_lead", 6));

    private SubterraneanBoreLogic() {
    }

    /** Deterministic initial reserves in [4000, 8000] for a position seed. */
    public static int initialReserves(long seed) {
        return initialReserves(seed, MIN_RESERVES, MAX_RESERVES);
    }

    /** Deterministic initial reserves in [minYield, max(minYield, maxYield)] for a position seed. */
    public static int initialReserves(long seed, int minYield, int maxYield) {
        int max = Math.max(minYield, maxYield);
        int span = max - minYield + 1;
        return minYield + (int) Math.floorMod(seed, span);
    }

    /** Deterministic output item id for extraction number {@code extractedIndex} (0-based). */
    public static String outputForOp(long seed, long extractedIndex) {
        long z = seed + extractedIndex * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        int roll = (int) Math.floorMod(z, 100);
        int cumulative = 0;
        for (WeightedOutput output : OUTPUT_TABLE) {
            cumulative += output.weight();
            if (roll < cumulative) {
                return output.itemId();
            }
        }
        return OUTPUT_TABLE.get(OUTPUT_TABLE.size() - 1).itemId();
    }

    /** Remaining reserves as a percentage in [0, 100] (100 before any extraction). */
    public static int remainingPct(int totalReserves, long extracted) {
        if (totalReserves <= 0) {
            return 0;
        }
        long remaining = Math.max(0L, totalReserves - extracted);
        return (int) Math.round(100.0 * remaining / totalReserves);
    }

    public static boolean isDepleted(int totalReserves, long extracted) {
        return totalReserves > 0 && extracted >= totalReserves;
    }
}
