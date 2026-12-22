package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.1.2/26.2 shape: vanilla slots take no section argument. */
public final class MoltaSlots {
    private MoltaSlots() {
    }

    public static Slot player(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y);
    }

    public static Slot input(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y);
    }
}
