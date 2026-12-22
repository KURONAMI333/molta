package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaItemHandler;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Exposes a {@link MoltaItemHandler} as a NeoForge {@link ResourceHandler} of
 * {@link ItemResource}. Every mutation is recorded in the {@link SnapshotJournal}
 * shared by all adapters of the same delegate (see {@link NeoSharedJournals}) so
 * that an outer transaction can roll the inventory back exactly once, and pending
 * change notifications are flushed once the root transaction commits.
 */
public class NeoItemHandlerAdapter implements ResourceHandler<ItemResource> {
    private final MoltaItemHandler delegate;
    private final SnapshotJournal<Object> journal;

    public NeoItemHandlerAdapter(MoltaItemHandler delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
        this.journal = NeoSharedJournals.forItem(delegate);
    }

    public MoltaItemHandler getMoltaDelegate() {
        return this.delegate;
    }

    @Override
    public int size() {
        return this.delegate.getSlots();
    }

    @Override
    public ItemResource getResource(int index) {
        checkIndex(index);
        return ItemResource.of(this.delegate.getStackInSlot(index));
    }

    @Override
    public long getAmountAsLong(int index) {
        checkIndex(index);
        return this.delegate.getStackInSlot(index).getCount();
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        checkIndex(index);
        if (resource.isEmpty()) {
            return 0;
        }
        return Math.min(this.delegate.getSlotLimit(index), resource.getMaxStackSize());
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        if (index < 0 || index >= this.delegate.getSlots() || resource.isEmpty()) {
            return false;
        }
        return this.delegate.isItemValid(index, resource.toStack(1));
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= this.delegate.getSlots() || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        ItemStack remaining = this.delegate.insertItem(index, resource.toStack(amount), false);
        return amount - remaining.getCount();
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= this.delegate.getSlots() || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        ItemStack current = this.delegate.getStackInSlot(index);
        if (!resource.matches(current)) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        return this.delegate.extractItem(index, amount, false).getCount();
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= this.delegate.getSlots()) {
            throw new IndexOutOfBoundsException("slot " + index + " out of bounds for " + this.delegate.getSlots() + " slots");
        }
    }
}
