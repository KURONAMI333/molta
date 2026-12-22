package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.4 shape: {@link Slot} requires a narration section; machine slots are container slots. */
public class MoltaSlotBase extends Slot {
    public MoltaSlotBase(Container container, int index, int x, int y) {
        super(container, index, x, y, Slot.Section.CONTAINER);
    }
}
