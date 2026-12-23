package com.kuronami.molta.logic;

/**
 * Pure classification rules for what the steam harvester dock may harvest
 * and how to regenerate it. No Minecraft references: callers translate block
 * state probes into plain flags. Every branch shares one drop pass so a
 * harvest can never duplicate drops.
 */
public final class CropHarvestLogic {
    public enum HarvestKind {
        /** Never harvest this state. */
        NONE,
        /** Vanilla crop block: replant to age 0, consuming one seed if dropped. */
        CROP_REPLANT,
        /** Nether wart: reset age to 0. */
        NETHER_WART,
        /** Sweet berry bush: reset age to 1 (vanilla regrowth). */
        SWEET_BERRY,
        /** Cocoa: keep facing, reset age to 0, consume one cocoa bean if dropped. */
        COCOA,
        /** Upper sugar cane / bamboo segment: break only, keep the root. */
        TOP_STALK,
        /** Generic age-property mod crop: reset age to 0, consume seed if dropped. */
        GENERIC_AGE_REPLANT
    }

    private CropHarvestLogic() {
    }

    /**
     * Classify a block state. A block entity, fluid or excluded block always
     * yields {@link HarvestKind#NONE}. Stalks are harvested only when another
     * segment of the same block sits below them. All other kinds require a
     * mature {@code age} property.
     */
    public static HarvestKind classify(boolean isCrop, boolean isNetherWart, boolean isSweetBerry, boolean isCocoa,
            boolean isStalk, boolean hasSameStalkBelow, boolean hasBlockEntity, boolean hasFluid, boolean isExcluded,
            boolean hasAge, int ageValue, int ageMax) {
        if (hasBlockEntity || hasFluid || isExcluded) {
            return HarvestKind.NONE;
        }
        if (isStalk) {
            return hasSameStalkBelow ? HarvestKind.TOP_STALK : HarvestKind.NONE;
        }
        if (!hasAge || ageMax <= 0 || ageValue < ageMax) {
            return HarvestKind.NONE;
        }
        if (isCrop) {
            return HarvestKind.CROP_REPLANT;
        }
        if (isNetherWart) {
            return HarvestKind.NETHER_WART;
        }
        if (isSweetBerry) {
            return HarvestKind.SWEET_BERRY;
        }
        if (isCocoa) {
            return HarvestKind.COCOA;
        }
        if (ageMax >= 2) {
            return HarvestKind.GENERIC_AGE_REPLANT;
        }
        return HarvestKind.NONE;
    }

    /** True when the kind replants the same block instead of clearing it. */
    public static boolean replants(HarvestKind kind) {
        return kind == HarvestKind.CROP_REPLANT || kind == HarvestKind.NETHER_WART
                || kind == HarvestKind.SWEET_BERRY || kind == HarvestKind.COCOA;
    }

    /** True when one dropped seed is consumed to replant at age 0. */
    public static boolean consumesSeed(HarvestKind kind) {
        return kind == HarvestKind.CROP_REPLANT || kind == HarvestKind.NETHER_WART
                || kind == HarvestKind.COCOA || kind == HarvestKind.GENERIC_AGE_REPLANT;
    }
}
