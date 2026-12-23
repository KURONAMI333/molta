package com.kuronami.molta.logic;

import java.util.List;

/**
 * Pure selection rules for the steam saw's stonecutting fallback: given the
 * candidate result ids of every matching stonecutting recipe, which index
 * does the ghost target slot pick? No Minecraft references.
 */
public final class StonecuttingSelectionLogic {
    private StonecuttingSelectionLogic() {
    }

    /**
     * Index of the candidate whose result id equals {@code targetResultId}.
     * An empty or null target keeps the legacy first-match behaviour (0).
     * A non-empty target that matches no candidate returns -1 so the saw
     * stops instead of cutting the wrong block.
     */
    public static int selectIndex(List<String> candidateResultIds, String targetResultId) {
        if (targetResultId == null || targetResultId.isEmpty() || candidateResultIds == null) {
            return 0;
        }
        for (int i = 0; i < candidateResultIds.size(); i++) {
            if (targetResultId.equals(candidateResultIds.get(i))) {
                return i;
            }
        }
        return -1;
    }
}
