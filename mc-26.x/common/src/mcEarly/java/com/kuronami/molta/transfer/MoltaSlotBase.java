package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** 26.1.2/26.2 shape: {@link Slot} has a four-argument constructor. */
public class MoltaSlotBase extends Slot {
    public MoltaSlotBase(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }
}
