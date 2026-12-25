package com.kuronami.molta.logic;

/**
 * Pure decision helper for the steam furnace two-input hold behavior.
 *
 * <p>The furnace prefers {@code molta:steam_smelting} recipes (primary +
 * secondary) and only falls back to vanilla smelting on the primary input
 * when no two-input recipe is active. Without a hold, the primary input would
 * leak into the vanilla fallback during the single tick a pipe-fed secondary
 * stack is empty (for example quartz turning into smooth quartz while the
 * quartz + coal dust silicon recipe waits for its next coal dust).
 */
public final class SteamFurnaceLogic {

    /** Ticks to hold the vanilla fallback after a two-input recipe ran (2 seconds). */
    public static final int TWO_INPUT_GRACE_TICKS = 40;

    private SteamFurnaceLogic() {
    }

    /**
     * Returns {@code true} when the furnace must wait instead of running the
     * vanilla smelting fallback.
     *
     * @param secondaryNonEmpty            {@code true} when the secondary slot holds an item
     * @param twoInputGraceTicks           remaining grace ticks after a two-input craft
     * @param primaryMatchesTwoInputRecipe {@code true} when any two-input steam
     *                                     smelting recipe accepts the primary slot
     */
    public static boolean shouldHoldForTwoInput(boolean secondaryNonEmpty,
            int twoInputGraceTicks,
            boolean primaryMatchesTwoInputRecipe) {
        if (secondaryNonEmpty) {
            return true;
        }
        return twoInputGraceTicks > 0 && primaryMatchesTwoInputRecipe;
    }
}
