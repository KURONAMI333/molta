package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.ItemFilterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

public class ItemFilterMenu extends AbstractContainerMenu {
    public static final int BUTTON_TOGGLE_MODE = 0;
    public static final int BUTTON_CYCLE_PRIORITY = 1;
    public static final int BUTTON_CYCLE_STOCK = 2;

    private final ItemFilterBlockEntity filter;
    private final IntSplitContainerData data = new IntSplitContainerData(3);

    public ItemFilterMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveFilter(playerInventory, pos));
    }

    private static ItemFilterBlockEntity resolveFilter(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof ItemFilterBlockEntity filter ? filter : null;
    }

    public ItemFilterMenu(int windowId, Inventory playerInventory, ItemFilterBlockEntity filter) {
        super(ModMenus.ITEM_FILTER.get(), windowId);
        this.filter = filter;
        MoltaItemInventory inv = filter != null ? filter.getInventory() : new MoltaItemInventory(10);
        for (int i = 0; i < 9; i++) {
            addSlot(new MoltaSlot(inv, i, 8 + i * 18, 23));
        }
        addSlot(new MoltaSlot(inv, 9, 80, 47));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromFilter();
    }

    public ItemFilterBlockEntity filter() {
        return filter;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromFilter() {
        if (filter == null) {
            return;
        }
        data.setValue(0, filter.isWhitelist() ? 1 : 0);
        data.setValue(1, filter.getPriority());
        data.setValue(2, filter.getStockLimit());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (filter != null) {
            if (id == BUTTON_TOGGLE_MODE) {
                filter.toggleMode();
                refreshFromFilter();
                return true;
            }
            if (id == BUTTON_CYCLE_PRIORITY) {
                filter.cyclePriority();
                refreshFromFilter();
                return true;
            }
            if (id == BUTTON_CYCLE_STOCK) {
                filter.cycleStockLimit();
                refreshFromFilter();
                return true;
            }
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public void broadcastChanges() {
        refreshFromFilter();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = filter;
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
        if (index < 10) {
            if (!moveItemStackTo(stack, 10, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 10, false)) {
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
