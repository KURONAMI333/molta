package com.kuronami.molta.logic;

/**
 * Shared rules for molten coating ("浴びせ成型") recipes, which use the
 * casting table with a metal item as the base and a molten metal stream that
 * coats it.
 */
public final class MoltenCoatingLogic {
    private MoltenCoatingLogic() {
    }

    /**
     * Limits how many coating results can be produced in one batch.
     *
     * @param consumeCast true when each base item is consumed by the coating
     * @param batch       the batch size the fluid volume would allow
     * @param castCount   number of base items currently in the cast slot
     * @return 0 when there is no base item or batch, the base item count when
     *         the cast is consumed, or the fluid-limited batch when the cast is
     *         reusable
     */
    public static int batchLimit(boolean consumeCast, int batch, int castCount) {
        if (batch <= 0 || castCount <= 0) {
            return 0;
        }
        return consumeCast ? Math.min(batch, castCount) : batch;
    }
}
