package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.1.2/26.2 shape: anonymous crafting-grid slots use the four-argument constructor. */
public class MoltaInputSlotBase extends Slot {
    public MoltaInputSlotBase(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }
}
