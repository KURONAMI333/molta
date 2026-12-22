package com.kuronami.molta.fabric.adapter;

/**
 * 26.1.2/26.2 shape: fuel and compost values are data-driven registries here,
 * and the item components used by 26.3+ do not exist yet.
 */
public final class MoltaFabricDataCompat {

    private MoltaFabricDataCompat() {
    }

    public static void registerFuelAndCompost() {
        // No item-component registration on 26.1.2/26.2: sawdust simply is not fuel.
    }
}
