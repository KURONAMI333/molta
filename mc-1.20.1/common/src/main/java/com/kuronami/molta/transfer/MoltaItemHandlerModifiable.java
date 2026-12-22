package com.kuronami.molta.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * Item handler that allows direct slot replacement.
 */
public interface MoltaItemHandlerModifiable extends MoltaItemHandler {
    void setStackInSlot(int slot, ItemStack stack);
}
