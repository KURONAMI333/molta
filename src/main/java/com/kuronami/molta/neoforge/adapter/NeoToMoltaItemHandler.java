package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaItemHandlerModifiable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Exposes a NeoForge {@link IItemHandler} as a {@link MoltaItemHandlerModifiable}.
 * Direct slot writes require the wrapped handler to implement
 * {@link IItemHandlerModifiable}.
 */
public class NeoToMoltaItemHandler implements MoltaItemHandlerModifiable {
    private final IItemHandler delegate;

    public NeoToMoltaItemHandler(IItemHandler delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
    }

    public IItemHandler getNeoDelegate() {
        return this.delegate;
    }

    @Override
    public int getSlots() {
        return this.delegate.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return this.delegate.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return this.delegate.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return this.delegate.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return this.delegate.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return this.delegate.isItemValid(slot, stack);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (this.delegate instanceof IItemHandlerModifiable modifiable) {
            modifiable.setStackInSlot(slot, stack);
            return;
        }
        throw new UnsupportedOperationException("Delegate item handler is not modifiable");
    }
}
