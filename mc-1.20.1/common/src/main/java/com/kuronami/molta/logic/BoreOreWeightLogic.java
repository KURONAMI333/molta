package com.kuronami.molta.logic;

import java.util.Map;
import java.util.TreeMap;

/**
 * Pure weighting rules for the subterranean bore's learned overworld ore
 * table: vein weights multiply instead of adding, and the rare gems are
 * capped so the everyday ores stay the bore's main output.
 */
public final class BoreOreWeightLogic {

    /** Gem ores may fill at most this share of the whole bore table, each. */
    public static final int GEM_WEIGHT_SHARE_PERCENT = 6;

    private BoreOreWeightLogic() {
    }

    /** Product of two weights, clamped to the positive int range. */
    public static int safeMultiply(int a, int b) {
        long product = (long) a * (long) b;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, product));
    }

    /**
     * Caps diamond and emerald so the everyday ores (iron, copper, coal, tin,
     * lead) stay the bore's main output instead of the rare gems. Each gem is
     * limited to {@link #GEM_WEIGHT_SHARE_PERCENT} percent of the final table.
     */
    public static Map<String, Integer> capGemWeights(Map<String, Integer> weights) {
        Map<String, Integer> capped = new TreeMap<>(weights);
        long nonGemTotal = 0L;
        for (Map.Entry<String, Integer> entry : capped.entrySet()) {
            if (!isGemOreDrop(entry.getKey())) {
                nonGemTotal += entry.getValue();
            }
        }
        int cap = (int) Math.max(1L,
                nonGemTotal * GEM_WEIGHT_SHARE_PERCENT / (100 - GEM_WEIGHT_SHARE_PERCENT));
        for (Map.Entry<String, Integer> entry : capped.entrySet()) {
            if (isGemOreDrop(entry.getKey())) {
                entry.setValue(Math.min(entry.getValue(), cap));
            }
        }
        return capped;
    }

    /** Diamond and emerald: the two rare gem drops a bore must not flood. */
    public static boolean isGemOreDrop(String itemId) {
        String path = itemId.substring(itemId.indexOf(':') + 1);
        return path.equals("diamond") || path.equals("emerald");
    }
}
