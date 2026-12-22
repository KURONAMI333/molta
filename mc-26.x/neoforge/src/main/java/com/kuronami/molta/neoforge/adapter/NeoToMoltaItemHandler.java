package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaItemHandlerModifiable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * Exposes a NeoForge {@link ResourceHandler} of {@link ItemResource} as a
 * {@link MoltaItemHandlerModifiable}. Every mutation runs in the current
 * transaction (or a root one when none is open) that is committed only when it
 * is not a simulation.
 */
public class NeoToMoltaItemHandler implements MoltaItemHandlerModifiable {
    private final ResourceHandler<ItemResource> delegate;

    public NeoToMoltaItemHandler(ResourceHandler<ItemResource> delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
    }

    public ResourceHandler<ItemResource> getNeoDelegate() {
        return this.delegate;
    }

    @Override
    public int getSlots() {
        return this.delegate.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemUtil.getStack(this.delegate, slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int requested = stack.getCount();
        int inserted = NeoTransactionRunner.run(!simulate,
                transaction -> this.delegate.insert(slot, ItemResource.of(stack), requested, transaction));
        return inserted >= requested ? ItemStack.EMPTY : stack.copyWithCount(requested - inserted);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemResource current = this.delegate.getResource(slot);
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int extracted = NeoTransactionRunner.run(!simulate,
                transaction -> this.delegate.extract(slot, current, amount, transaction));
        return current.toStack(extracted);
    }

    @Override
    public int getSlotLimit(int slot) {
        return this.delegate.getCapacityAsInt(slot, this.delegate.getResource(slot));
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !stack.isEmpty() && this.delegate.isValid(slot, ItemResource.of(stack));
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        NeoTransactionRunner.run(true, transaction -> {
            ItemResource current = this.delegate.getResource(slot);
            int amount = this.delegate.getAmountAsInt(slot);
            if (amount > 0) {
                this.delegate.extract(slot, current, amount, transaction);
            }
            if (!stack.isEmpty()) {
                this.delegate.insert(slot, ItemResource.of(stack), stack.getCount(), transaction);
            }
            return stack.getCount();
        });
    }
}
