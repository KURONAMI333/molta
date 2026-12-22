package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.transfer.MoltaItemHandler;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Exposes a {@link MoltaItemHandler} as a Fabric Transfer API
 * {@link Storage}{@code <ItemVariant>} with rollback-safe snapshot support.
 */
public final class FabricItemStorage extends SnapshotParticipant<Object> implements Storage<ItemVariant> {

    private final MoltaItemHandler delegate;

    public FabricItemStorage(MoltaItemHandler delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    public MoltaItemHandler getMoltaDelegate() {
        return delegate;
    }

    @Override
    protected Object createSnapshot() {
        return delegate.captureSnapshot();
    }

    @Override
    protected void readSnapshot(Object snapshot) {
        delegate.restoreSnapshot(snapshot);
    }

    @Override
    protected void onFinalCommit() {
        delegate.onFinalCommit();
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0L) {
            return 0L;
        }
        int limit = (int) Math.min(maxAmount, Integer.MAX_VALUE);
        int slots = delegate.getSlots();
        int simRemaining = limit;
        for (int slot = 0; slot < slots && simRemaining > 0; slot++) {
            int attempt = Math.min(simRemaining, Math.max(1, delegate.getSlotLimit(slot)));
            ItemStack probe = resource.toStack(attempt);
            ItemStack leftover = delegate.insertItem(slot, probe, true);
            simRemaining -= (attempt - leftover.getCount());
        }
        if (simRemaining == limit) {
            return 0L;
        }

        updateSnapshots(transaction);
        int remaining = limit;
        for (int slot = 0; slot < slots && remaining > 0; slot++) {
            int attempt = Math.min(remaining, Math.max(1, delegate.getSlotLimit(slot)));
            ItemStack toInsert = resource.toStack(attempt);
            ItemStack leftover = delegate.insertItem(slot, toInsert, false);
            remaining -= (attempt - leftover.getCount());
        }
        return limit - remaining;
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0L) {
            return 0L;
        }
        int limit = (int) Math.min(maxAmount, Integer.MAX_VALUE);
        int slots = delegate.getSlots();
        int simRemaining = limit;
        for (int slot = 0; slot < slots && simRemaining > 0; slot++) {
            ItemStack inSlot = delegate.getStackInSlot(slot);
            if (!inSlot.isEmpty() && resource.matches(inSlot)) {
                ItemStack extracted = delegate.extractItem(slot, simRemaining, true);
                simRemaining -= extracted.getCount();
            }
        }
        if (simRemaining == limit) {
            return 0L;
        }

        updateSnapshots(transaction);
        int remaining = limit;
        for (int slot = 0; slot < slots && remaining > 0; slot++) {
            ItemStack inSlot = delegate.getStackInSlot(slot);
            if (!inSlot.isEmpty() && resource.matches(inSlot)) {
                ItemStack extracted = delegate.extractItem(slot, remaining, false);
                remaining -= extracted.getCount();
            }
        }
        return limit - remaining;
    }

    @Override
    public Iterator<StorageView<ItemVariant>> iterator() {
        int slots = delegate.getSlots();
        if (slots <= 0) {
            return Collections.emptyIterator();
        }
        List<StorageView<ItemVariant>> views = new ArrayList<>(slots);
        for (int i = 0; i < slots; i++) {
            views.add(new SlotView(i));
        }
        return views.iterator();
    }

    private final class SlotView implements StorageView<ItemVariant> {
        private final int slot;

        private SlotView(int slot) {
            this.slot = slot;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (resource == null || resource.isBlank() || maxAmount <= 0L) {
                return 0L;
            }
            ItemStack inSlot = delegate.getStackInSlot(slot);
            if (inSlot.isEmpty() || !resource.matches(inSlot)) {
                return 0L;
            }
            int limit = (int) Math.min(maxAmount, Integer.MAX_VALUE);
            ItemStack sim = delegate.extractItem(slot, limit, true);
            if (sim.isEmpty()) {
                return 0L;
            }
            updateSnapshots(transaction);
            ItemStack extracted = delegate.extractItem(slot, limit, false);
            return extracted.getCount();
        }

        @Override
        public boolean isResourceBlank() {
            return delegate.getStackInSlot(slot).isEmpty();
        }

        @Override
        public ItemVariant getResource() {
            ItemStack stack = delegate.getStackInSlot(slot);
            return stack.isEmpty() ? ItemVariant.blank() : ItemVariant.of(stack);
        }

        @Override
        public long getAmount() {
            return delegate.getStackInSlot(slot).getCount();
        }

        @Override
        public long getCapacity() {
            ItemStack stack = delegate.getStackInSlot(slot);
            int slotLimit = delegate.getSlotLimit(slot);
            return stack.isEmpty() ? slotLimit : Math.min(slotLimit, stack.getMaxStackSize());
        }
    }
}
