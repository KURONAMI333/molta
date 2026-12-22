package com.kuronami.molta.transfer;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Slot-based item inventory. API and NBT format ({@code Items} list with
 * per-entry {@code Slot} plus {@code Size}) match the 1.21.1 baseline. A
 * {@code Size} key in the loaded tag resizes the inventory before slots are
 * read, which keeps existing crate saves loadable across tiers.
 *
 * <p>While a snapshot transaction is open, change notifications are deferred
 * and flushed once by {@link #onFinalCommit()}. Restoring a snapshot never
 * fires {@link #onContentsChanged(int)}.
 */
public class MoltaItemInventory implements MoltaItemHandlerModifiable {
    protected NonNullList<ItemStack> stacks;

    private int transactionDepth = 0;
    private final Set<Integer> pendingSlots = new LinkedHashSet<>();

    private record InventorySnapshot(ItemStack[] stacks, int previousDepth, Set<Integer> previousPending) {
    }

    public MoltaItemInventory() {
        this(1);
    }

    public MoltaItemInventory(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public MoltaItemInventory(NonNullList<ItemStack> stacks) {
        this.stacks = stacks;
    }

    public void setSize(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        validateSlotIndex(slot);
        this.stacks.set(slot, stack);
        this.markContentsChanged(slot);
    }

    @Override
    public int getSlots() {
        return this.stacks.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        validateSlotIndex(slot);
        return this.stacks.get(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!isItemValid(slot, stack)) {
            return stack;
        }
        validateSlotIndex(slot);

        ItemStack existing = this.stacks.get(slot);
        int limit = getStackLimit(slot, stack);
        if (!existing.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(stack, existing)) {
                return stack;
            }
            limit -= existing.getCount();
        }
        if (limit <= 0) {
            return stack;
        }

        boolean overflow = stack.getCount() > limit;
        if (!simulate) {
            if (existing.isEmpty()) {
                this.stacks.set(slot, overflow ? stack.copyWithCount(limit) : stack.copy());
            } else {
                existing.grow(overflow ? limit : stack.getCount());
            }
            this.markContentsChanged(slot);
        }
        return overflow ? stack.copyWithCount(stack.getCount() - limit) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        validateSlotIndex(slot);
        ItemStack existing = this.stacks.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int toExtract = Math.min(amount, existing.getMaxStackSize());
        if (existing.getCount() <= toExtract) {
            if (!simulate) {
                this.stacks.set(slot, ItemStack.EMPTY);
                this.markContentsChanged(slot);
                return existing;
            }
            return existing.copy();
        }
        if (!simulate) {
            this.stacks.set(slot, existing.copyWithCount(existing.getCount() - toExtract));
            this.markContentsChanged(slot);
        }
        return existing.copyWithCount(toExtract);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    protected int getStackLimit(int slot, ItemStack stack) {
        return Math.min(this.getSlotLimit(slot), stack.getMaxStackSize());
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        ListTag items = new ListTag();
        for (int i = 0; i < this.stacks.size(); i++) {
            ItemStack stack = this.stacks.get(i);
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Slot", i);
                entry.store(ItemStack.MAP_CODEC, stack);
                items.add(entry);
            }
        }
        CompoundTag nbt = new CompoundTag();
        nbt.put("Items", items);
        nbt.putInt("Size", this.stacks.size());
        return nbt;
    }

    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        int size = nbt.getIntOr("Size", this.stacks.size());
        this.setSize(size);
        ListTag items = nbt.getListOrEmpty("Items");
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompoundOrEmpty(i);
            int slot = entry.getIntOr("Slot", -1);
            if (slot >= 0 && slot < this.stacks.size()) {
                entry.read(ItemStack.MAP_CODEC).ifPresent(stack -> this.stacks.set(slot, stack));
            }
        }
        this.onLoad();
    }

    public void save(ValueOutput output) {
        ValueOutput.TypedOutputList<ItemStackWithSlot> items = output.list("Items", ItemStackWithSlot.CODEC);
        for (int i = 0; i < this.stacks.size(); i++) {
            ItemStack stack = this.stacks.get(i);
            if (!stack.isEmpty()) {
                items.add(new ItemStackWithSlot(i, stack));
            }
        }
        output.putInt("Size", this.stacks.size());
    }

    public void load(ValueInput input) {
        int size = input.getIntOr("Size", this.stacks.size());
        this.setSize(size);
        for (ItemStackWithSlot item : input.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
            int slot = item.slot();
            if (slot >= 0 && slot < this.stacks.size()) {
                this.stacks.set(slot, item.stack());
            }
        }
        this.onLoad();
    }

    protected void onLoad() {
    }

    protected void onContentsChanged(int slot) {
    }

    protected void validateSlotIndex(int slot) {
        if (slot < 0 || slot >= this.stacks.size()) {
            throw new RuntimeException("Slot " + slot + " not in valid range - [0," + this.stacks.size() + ")");
        }
    }

    void restoreStacksWithoutNotification(ItemStack[] snapshot) {
        this.stacks = NonNullList.withSize(snapshot.length, ItemStack.EMPTY);
        for (int i = 0; i < snapshot.length; i++) {
            ItemStack stack = snapshot[i];
            this.stacks.set(i, stack == null ? ItemStack.EMPTY : stack.copy());
        }
        this.transactionDepth = Math.max(0, this.transactionDepth - 1);
        this.pendingSlots.clear();
    }

    private void markContentsChanged(int slot) {
        if (this.transactionDepth > 0) {
            this.pendingSlots.add(slot);
        } else {
            this.onContentsChanged(slot);
        }
    }

    @Override
    public Object captureSnapshot() {
        ItemStack[] copy = new ItemStack[this.stacks.size()];
        for (int i = 0; i < copy.length; i++) {
            copy[i] = this.stacks.get(i).copy();
        }
        InventorySnapshot snap = new InventorySnapshot(copy, this.transactionDepth,
                new LinkedHashSet<>(this.pendingSlots));
        this.transactionDepth++;
        return snap;
    }

    @Override
    public void restoreSnapshot(Object snapshot) {
        if (snapshot instanceof InventorySnapshot snap) {
            this.stacks = NonNullList.withSize(snap.stacks().length, ItemStack.EMPTY);
            for (int i = 0; i < snap.stacks().length; i++) {
                ItemStack stack = snap.stacks()[i];
                this.stacks.set(i, stack == null ? ItemStack.EMPTY : stack.copy());
            }
            this.transactionDepth = Math.max(0, snap.previousDepth());
            this.pendingSlots.clear();
            if (snap.previousPending() != null) {
                this.pendingSlots.addAll(snap.previousPending());
            }
        } else if (snapshot instanceof ItemStack[] stacks) {
            this.restoreStacksWithoutNotification(stacks);
        }
    }

    @Override
    public void onFinalCommit() {
        boolean notify = this.transactionDepth > 0 && !this.pendingSlots.isEmpty();
        Set<Integer> slots = new LinkedHashSet<>(this.pendingSlots);
        this.pendingSlots.clear();
        this.transactionDepth = 0;
        if (notify) {
            for (int slot : slots) {
                if (slot >= 0 && slot < this.stacks.size()) {
                    this.onContentsChanged(slot);
                }
            }
        }
    }
}
