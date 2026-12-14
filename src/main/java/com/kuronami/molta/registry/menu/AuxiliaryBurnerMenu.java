package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.AuxiliaryBurnerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class AuxiliaryBurnerMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 80;
    public static final int SLOT_Y = 47;
    public static final int SLOT_OUTPUT_X = 114;
    public static final int SLOT_OUTPUT_Y = 47;
    /** Menu index of the container-output slot (after the fuel slot). */
    public static final int OUTPUT_INDEX = 1;

    private final AuxiliaryBurnerBlockEntity burner;
    private final IntSplitContainerData data = new IntSplitContainerData(2);

    public AuxiliaryBurnerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveBurner(playerInventory, pos));
    }

    private static AuxiliaryBurnerBlockEntity resolveBurner(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof AuxiliaryBurnerBlockEntity burner ? burner : null;
    }

    public AuxiliaryBurnerMenu(int windowId, Inventory playerInventory, AuxiliaryBurnerBlockEntity burner) {
        super(ModMenus.AUXILIARY_BURNER.get(), windowId);
        this.burner = burner;
        ItemStackHandler inv = burner != null ? burner.getInventory() : new ItemStackHandler(1);
        ItemStackHandler out = burner != null ? burner.getContainerOutput() : new ItemStackHandler(1);
        addSlot(new SlotItemHandler(inv, 0, SLOT_X, SLOT_Y));
        addSlot(SteamBoilerMenu.outputSlot(out, SLOT_OUTPUT_X, SLOT_OUTPUT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromBurner();
    }

    public AuxiliaryBurnerBlockEntity burner() {
        return burner;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromBurner() {
        if (burner == null) {
            return;
        }
        data.setValue(0, burner.getBurnTime());
        data.setValue(1, burner.getBurnDuration());
    }

    @Override
    public void broadcastChanges() {
        refreshFromBurner();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = burner;
        if (be == null || be.isRemoved() || be.getLevel() == null) {
            return false;
        }
        if (be.getLevel().getBlockEntity(be.getBlockPos()) != be) {
            return false;
        }
        return player.distanceToSqr(
                be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return result;
        }
        ItemStack stack = slot.getItem();
        result = stack.copy();
        if (index <= OUTPUT_INDEX) {
            if (!moveItemStackTo(stack, OUTPUT_INDEX + 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, OUTPUT_INDEX, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }
}
