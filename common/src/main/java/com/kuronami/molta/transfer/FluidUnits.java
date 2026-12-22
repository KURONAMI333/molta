package com.kuronami.molta.transfer;

/**
 * Conversion constants between millibuckets (the common Molta unit) and
 * Fabric-style droplets (1 mB = 81 droplets).
 */
public final class FluidUnits {
    /** Number of Fabric droplets in one millibucket. */
    public static final long DROPLETS_PER_MB = 81L;

    private FluidUnits() {
    }

    /** Converts millibuckets to droplets. */
    public static long mbToDroplets(long millibuckets) {
        return millibuckets * DROPLETS_PER_MB;
    }

    /**
     * Converts droplets to millibuckets, rounding down. Fractional millibuckets
     * are dropped (e.g. 27,000 droplets = 333 mB).
     */
    public static int dropletsToMbFloor(long droplets) {
        if (droplets <= 0L) {
            return 0;
        }
        long mb = droplets / DROPLETS_PER_MB;
        return mb > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) mb;
    }
}
