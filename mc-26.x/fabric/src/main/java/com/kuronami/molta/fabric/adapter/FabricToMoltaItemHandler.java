package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.transfer.MoltaItemHandler;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Adapts an external Fabric {@link Storage}{@code <ItemVariant>} (including
 * vanilla {@link SlottedStorage} containers) into {@link MoltaItemHandler}.
 */
public final class FabricToMoltaItemHandler implements MoltaItemHandler {

    private final Storage<ItemVariant> storage;

    public FabricToMoltaItemHandler(Storage<ItemVariant> storage) {
        this.storage = Objects.requireNonNull(storage, "storage");
    }

    private List<StorageView<ItemVariant>> views() {
        List<StorageView<ItemVariant>> list = new ArrayList<>();
        for (StorageView<ItemVariant> view : storage) {
            list.add(view);
        }
        return list;
    }

    @Override
    public int getSlots() {
        if (storage instanceof SlottedStorage<ItemVariant> slotted) {
            return slotted.getSlotCount();
        }
        return Math.max(1, views().size());
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (storage instanceof SlottedStorage<ItemVariant> slotted) {
            if (slot < 0 || slot >= slotted.getSlotCount()) {
                return ItemStack.EMPTY;
            }
            SingleSlotStorage<ItemVariant> s = slotted.getSlot(slot);
            if (s.isResourceBlank() || s.getAmount() <= 0L) {
                return ItemStack.EMPTY;
            }
            return s.getResource().toStack((int) Math.min(s.getAmount(), Integer.MAX_VALUE));
        }
        List<StorageView<ItemVariant>> list = views();
        if (slot < 0 || slot >= list.size()) {
            return ItemStack.EMPTY;
        }
        StorageView<ItemVariant> view = list.get(slot);
        if (view.isResourceBlank() || view.getAmount() <= 0L) {
            return ItemStack.EMPTY;
        }
        return view.getResource().toStack((int) Math.min(view.getAmount(), Integer.MAX_VALUE));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemVariant variant = ItemVariant.of(stack);
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long inserted;
            if (storage instanceof SlottedStorage<ItemVariant> slotted) {
                if (slot < 0 || slot >= slotted.getSlotCount()) {
                    return stack;
                }
                inserted = slotted.getSlot(slot).insert(variant, stack.getCount(), tx);
            } else {
                inserted = storage.insert(variant, stack.getCount(), tx);
            }
            if (!simulate && inserted > 0L) {
                tx.commit();
            }
            int remaining = stack.getCount() - (int) inserted;
            return remaining <= 0 ? ItemStack.EMPTY : stack.copyWithCount(remaining);
        }
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            if (storage instanceof SlottedStorage<ItemVariant> slotted) {
                if (slot < 0 || slot >= slotted.getSlotCount()) {
                    return ItemStack.EMPTY;
                }
                SingleSlotStorage<ItemVariant> s = slotted.getSlot(slot);
                if (s.isResourceBlank() || s.getAmount() <= 0L) {
                    return ItemStack.EMPTY;
                }
                ItemVariant variant = s.getResource();
                long extracted = s.extract(variant, amount, tx);
                if (extracted <= 0L) {
                    return ItemStack.EMPTY;
                }
                if (!simulate) {
                    tx.commit();
                }
                return variant.toStack((int) extracted);
            }
            List<StorageView<ItemVariant>> list = views();
            if (slot < 0 || slot >= list.size()) {
                return ItemStack.EMPTY;
            }
            StorageView<ItemVariant> view = list.get(slot);
            if (view.isResourceBlank() || view.getAmount() <= 0L) {
                return ItemStack.EMPTY;
            }
            ItemVariant variant = view.getResource();
            long extracted = view.extract(variant, amount, tx);
            if (extracted <= 0L) {
                return ItemStack.EMPTY;
            }
            if (!simulate) {
                tx.commit();
            }
            return variant.toStack((int) extracted);
        }
    }

    @Override
    public int getSlotLimit(int slot) {
        if (storage instanceof SlottedStorage<ItemVariant> slotted) {
            if (slot < 0 || slot >= slotted.getSlotCount()) {
                return 0;
            }
            return (int) Math.min(slotted.getSlot(slot).getCapacity(), Integer.MAX_VALUE);
        }
        List<StorageView<ItemVariant>> list = views();
        if (slot < 0 || slot >= list.size()) {
            return 64;
        }
        return (int) Math.min(list.get(slot).getCapacity(), Integer.MAX_VALUE);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return insertItem(slot, stack.copyWithCount(1), true).isEmpty();
    }
}
