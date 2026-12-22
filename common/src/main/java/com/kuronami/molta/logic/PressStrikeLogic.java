package com.kuronami.molta.logic;

/**
 * Pure strike rules for the great forge press: how many units one impact
 * processes, which items it consumes, whether the steam can pay for it, and
 * the byproduct chance. No Minecraft references.
 */
public final class PressStrikeLogic {
    /** One strike processes at most this many units, however they are stacked. */
    public static final int MAX_PARALLEL = 8;

    private PressStrikeLogic() {
    }

    /**
     * Units of the anchor item available across slots, capped at
     * {@link #MAX_PARALLEL}. Twelve iron in one slot therefore still give
     * twelve units' worth of candidates, not one.
     */
    public static int matchingUnits(int[] slotCounts, boolean[] slotMatches, int perUnit) {
        if (slotCounts == null || slotMatches == null || perUnit <= 0) {
            return 0;
        }
        int units = 0;
        int slots = Math.min(slotCounts.length, slotMatches.length);
        for (int i = 0; i < slots; i++) {
            if (slotMatches[i] && slotCounts[i] > 0) {
                units += slotCounts[i] / perUnit;
            }
        }
        return Math.min(MAX_PARALLEL, units);
    }

    /** Items to take from each slot (slot order) to consume {@code units * perUnit}. */
    public static int[] consumePlan(int[] slotCounts, boolean[] slotMatches, int perUnit, int units) {
        int[] take = new int[slotCounts == null ? 0 : slotCounts.length];
        if (slotCounts == null || slotMatches == null) {
            return take;
        }
        int remaining = Math.max(0, units) * Math.max(1, perUnit);
        int slots = Math.min(slotCounts.length, slotMatches.length);
        for (int i = 0; i < slots && remaining > 0; i++) {
            if (!slotMatches[i]) {
                continue;
            }
            int taken = Math.min(remaining, slotCounts[i]);
            take[i] = taken;
            remaining -= taken;
        }
        return take;
    }

    /** True when the available steam (pool segment + internal tank) covers one impact. */
    public static boolean canPayImpact(int availableMb, int drawMb) {
        return drawMb <= 0 || availableMb >= drawMb;
    }

    /** Byproduct chance: the recipe's base chance plus the sieve bonus, capped at 1. */
    public static float secondaryChance(float baseChance, boolean sieve) {
        float chance = Math.max(0.0F, baseChance) + (sieve ? 0.20F : 0.0F);
        return Math.min(1.0F, chance);
    }
}
