package com.kuronami.molta.logic;

/**
 * Steam economy constants for the T1 boiler line (pure Java, no Minecraft types).
 *
 * <p>Total steam per fuel unit never changes with tier; faster boilers only
 * burn the same total faster.
 */
public final class SteamBalanceMath {

    /** One coal or charcoal yields 64,000 mB of steam (40 mB/t x 1,600 t at T1). */
    public static final int COAL_STEAM_MB = 64_000;

    /** One lava bucket yields an explicit 120,000 mB of steam (not vanilla furnace time). */
    public static final int LAVA_BUCKET_STEAM_MB = 120_000;

    /** 1,000 mB of geothermal fuel yields 240,000 mB of steam in the T2 lava boiler. */
    public static final long GEOTHERMAL_FUEL_PER_1000MB_STEAM = 240_000L;

    /** Water-to-steam expansion for ordinary steam: 1 mB water becomes 5 mB steam. */
    public static final int WATER_TO_STEAM_RATIO = 5;

    /** T1 boiler water draw: 8 mB/t water produces 40 mB/t steam. */
    public static final int BOILER_WATER_PER_TICK = 8;

    /** T1 boiler steam output: 40 mB/t while burning. */
    public static final int BOILER_STEAM_PER_TICK = 40;

    private SteamBalanceMath() {
    }

    /** Total steam (mB) obtained from one coal/charcoal at any tier. */
    public static int coalSteamMb() {
        return COAL_STEAM_MB;
    }

    /** Water (mB) needed to produce {@code steamMb} of ordinary steam. */
    public static int waterForSteam(int steamMb) {
        return steamMb / WATER_TO_STEAM_RATIO;
    }

    /** Steam (mB) produced from {@code waterMb} of water at the 1:5 ratio. */
    public static int steamForWater(int waterMb) {
        return waterMb * WATER_TO_STEAM_RATIO;
    }
}
