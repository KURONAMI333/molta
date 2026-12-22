package com.kuronami.molta.logic;

import java.util.Arrays;

/**
 * Pure math for factory loop mixing: when {@code N} machine loops play at
 * once each keeps only {@code 1 / sqrt(N)} of its volume (equal-power mix, so
 * the summed loudness does not grow with the machine count), and only the
 * nearest {@link #MAX_AUDIBLE_LOOPS} loops stay audible at all.
 */
public final class LoopAttenuationLogic {

    /** Loops kept audible around the player; farther ones are silenced. */
    public static final int MAX_AUDIBLE_LOOPS = 8;

    private LoopAttenuationLogic() {
    }

    /** Per-loop volume factor for {@code activeLoops} simultaneously playing loops. */
    public static float gainForActiveLoops(int activeLoops) {
        if (activeLoops <= 1) {
            return 1.0F;
        }
        return (float) (1.0 / Math.sqrt(activeLoops));
    }

    /**
     * Indices of the nearest up to {@link #MAX_AUDIBLE_LOOPS} entries of
     * {@code distanceSquared}, nearest first. Ties keep the lower index, so
     * the result is stable across calls.
     */
    public static int[] nearestAudible(double[] distanceSquared) {
        Integer[] indices = new Integer[distanceSquared.length];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }
        Arrays.sort(indices, (a, b) -> {
            int byDistance = Double.compare(distanceSquared[a], distanceSquared[b]);
            return byDistance != 0 ? byDistance : Integer.compare(a, b);
        });
        int keep = Math.min(MAX_AUDIBLE_LOOPS, indices.length);
        int[] result = new int[keep];
        for (int i = 0; i < keep; i++) {
            result[i] = indices[i];
        }
        return result;
    }

    /** True when index {@code i} is inside the {@link #nearestAudible} result. */
    public static boolean isAudible(int[] nearest, int i) {
        for (int index : nearest) {
            if (index == i) {
                return true;
            }
        }
        return false;
    }
}
