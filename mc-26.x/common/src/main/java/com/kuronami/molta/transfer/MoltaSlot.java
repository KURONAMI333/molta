package com.kuronami.molta.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory slot backed by a {@link MoltaItemHandler}. API shape matches the
 * 1.21.1 baseline slot.
 */
public class MoltaSlot extends MoltaSlotBase {
    private static final Container EMPTY_CONTAINER = new SimpleContainer(0);

    private final MoltaItemHandler itemHandler;
    protected final int index;

    public MoltaSlot(MoltaItemHandler itemHandler, int index, int xPosition, int yPosition) {
        super(EMPTY_CONTAINER, index, xPosition, yPosition);
        this.itemHandler = itemHandler;
        this.index = index;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return this.itemHandler.isItemValid(this.index, stack);
    }

    @Override
    public ItemStack getItem() {
        return this.getItemHandler().getStackInSlot(this.index);
    }

    @Override
    public void set(ItemStack stack) {
        if (!(this.getItemHandler() instanceof MoltaItemHandlerModifiable modifiable)) {
            throw new UnsupportedOperationException("Slot handler is not modifiable");
        }
        modifiable.setStackInSlot(this.index, stack);
        this.setChanged();
    }

    public void initialize(ItemStack stack) {
        if (!(this.getItemHandler() instanceof MoltaItemHandlerModifiable modifiable)) {
            throw new UnsupportedOperationException("Slot handler is not modifiable");
        }
        modifiable.setStackInSlot(this.index, stack);
        this.setChanged();
    }

    @Override
    public void onQuickCraft(ItemStack oldStackIn, ItemStack newStackIn) {
    }

    @Override
    public int getMaxStackSize() {
        return this.itemHandler.getSlotLimit(this.index);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return Math.min(stack.getMaxStackSize(), this.itemHandler.getSlotLimit(this.index));
    }

    @Override
    public boolean mayPickup(Player playerIn) {
        return !this.getItemHandler().extractItem(this.index, 1, true).isEmpty();
    }

    @Override
    public ItemStack remove(int amount) {
        return this.getItemHandler().extractItem(this.index, amount, false);
    }

    // NeoForge Slot extension (no @Override for pure-vanilla common compile).
    public boolean isSameInventory(Slot other) {
        return other instanceof MoltaSlot otherSlot && otherSlot.getItemHandler() == this.itemHandler;
    }

    public MoltaItemHandler getItemHandler() {
        return this.itemHandler;
    }
}
