package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.4 shape: anonymous crafting-grid slots are input slots. */
public class MoltaInputSlotBase extends Slot {
    public MoltaInputSlotBase(Container container, int index, int x, int y) {
        super(container, index, x, y, Slot.Section.INPUT);
    }
}
