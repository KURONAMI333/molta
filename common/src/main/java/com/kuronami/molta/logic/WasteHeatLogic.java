package com.kuronami.molta.logic;

/**
 * Waste-heat recovery rules (pure Java, no Minecraft types).
 *
 * <p>A waste-heat boiler facing a running steam-consuming machine recovers
 * 20% of that machine's per-tick steam draw as new steam. When several
 * waste-heat boilers face the same machine their combined recovery is capped
 * at {@link #MAX_COMBINED_STEAM_MB_PER_TICK} mB/t, split evenly (first
 * boilers by index take the remainder). Machines that are not waste-heat
 * sources (boilers included) always recover 0, which keeps the loop closed.
 */
public final class WasteHeatLogic {

    /** Recovery numerator: 1 part recovered per 5 parts consumed (20%). */
    public static final int RECOVERY_RATIO_NUM = 1;

    /** Recovery denominator: see {@link #RECOVERY_RATIO_NUM}. */
    public static final int RECOVERY_RATIO_DEN = 5;

    /** Combined cap for every waste-heat boiler facing one machine (mB/t). */
    public static final int MAX_COMBINED_STEAM_MB_PER_TICK = 20;

    private WasteHeatLogic() {
    }

    /** Steam one boiler may recover from a machine consuming {@code consumingSteamPerTick}. */
    public static int recoverableSteamMbPerTick(boolean isWasteHeatSource, int consumingSteamPerTick) {
        if (!isWasteHeatSource || consumingSteamPerTick <= 0) {
            return 0;
        }
        int recovered = consumingSteamPerTick * RECOVERY_RATIO_NUM / RECOVERY_RATIO_DEN;
        return Math.min(MAX_COMBINED_STEAM_MB_PER_TICK, recovered);
    }

    /** Combined recovery cap applied to one machine regardless of boiler count. */
    public static int combinedCapMbPerTick(boolean isWasteHeatSource, int consumingSteamPerTick) {
        return recoverableSteamMbPerTick(isWasteHeatSource, consumingSteamPerTick);
    }

    /**
     * Share for the boiler at {@code boilerIndex} (0-based, deterministic order)
     * among {@code boilerCount} boilers facing the same machine. Shares sum to
     * at most {@link #MAX_COMBINED_STEAM_MB_PER_TICK}.
     */
    public static int shareForBoiler(boolean isWasteHeatSource, int consumingSteamPerTick,
            int boilerIndex, int boilerCount) {
        if (!isWasteHeatSource || consumingSteamPerTick <= 0 || boilerCount <= 0) {
            return 0;
        }
        int index = Math.max(0, Math.min(boilerCount - 1, boilerIndex));
        int total = recoverableSteamMbPerTick(isWasteHeatSource, consumingSteamPerTick);
        int base = total / boilerCount;
        int remainder = total % boilerCount;
        return base + (index < remainder ? 1 : 0);
    }

    /** Water (mB) needed for {@code steamMb} of recovered steam at the 1:5 ratio. */
    public static int waterForSteam(int steamMb) {
        if (steamMb <= 0) {
            return 0;
        }
        return (steamMb + 4) / 5;
    }
}
