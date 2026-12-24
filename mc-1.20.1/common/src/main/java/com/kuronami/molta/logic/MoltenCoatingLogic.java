package com.kuronami.molta.logic;

/**
 * Pure casting/coating batch helpers with zero Minecraft registry imports
 * so unit tests can execute without triggering Minecraft Bootstrap.
 */
public final class MoltenCoatingLogic {

    private MoltenCoatingLogic() {
    }

    /**
     * Effective batch size for a casting recipe: zero when no base/cast item
     * is present, capped by the stack count when {@code consumeCast} is true,
     * and uncapped by stack count when using a reusable cast.
     */
    public static int batchLimit(boolean consumeCast, int batch, int castCount) {
        if (batch <= 0 || castCount <= 0) {
            return 0;
        }
        return consumeCast ? Math.min(batch, castCount) : batch;
    }
}
