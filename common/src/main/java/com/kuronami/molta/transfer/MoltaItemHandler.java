package com.kuronami.molta.transfer;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Slot-list item handler boundary. Mirrors the 1.21.1 NeoForge item handler
 * contract and adds transaction snapshot hooks.
 */
public interface MoltaItemHandler {
    int getSlots();

    ItemStack getStackInSlot(int slot);

    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    ItemStack extractItem(int slot, int amount, boolean simulate);

    int getSlotLimit(int slot);

    boolean isItemValid(int slot, ItemStack stack);

    /**
     * Captures every slot stack deeply. Custom handlers with additional state
     * must override this and include that state.
     */
    default Object captureSnapshot() {
        int slots = getSlots();
        ItemStack[] copy = new ItemStack[slots];
        for (int i = 0; i < slots; i++) {
            copy[i] = getStackInSlot(i).copy();
        }
        return copy;
    }

    /**
     * Restores a captured snapshot without firing change notifications.
     */
    default void restoreSnapshot(Object snapshot) {
        if (this instanceof MoltaItemInventory inventory && snapshot instanceof ItemStack[] stacks) {
            inventory.restoreStacksWithoutNotification(stacks);
        }
    }

    default void onFinalCommit() {
    }
}
