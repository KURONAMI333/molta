package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.4 shape: vanilla slots require a narration section. */
public final class MoltaSlots {
    private MoltaSlots() {
    }

    public static Slot player(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y, index < 9 ? Slot.Section.HOTBAR : Slot.Section.INVENTORY);
    }

    public static Slot input(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y, Slot.Section.INPUT);
    }
}
