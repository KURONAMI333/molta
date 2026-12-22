package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.LargeBronzeVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemHandlerModifiable;
import com.kuronami.molta.transfer.MoltaItemInventory;

/**
 * Large Bronze Vault menu: a 9x6 page of the 540-slot monument backed by
 * {@code large_bronze_vault_gui.png}. The displayed page is a synced data
 * slot; {@link #clickMenuButton} switches it (0 = previous, 1 = next) and
 * every slot re-reads the same page through a paging view of the handler.
 */
public class LargeBronzeVaultMenu extends AbstractContainerMenu {
    public static final int SLOTS_PER_PAGE = LargeBronzeVaultBlockEntity.SLOTS_PER_PAGE;
    public static final int PAGE_COUNT = LargeBronzeVaultBlockEntity.PAGE_COUNT;
    public static final int PLAYER_SLOTS = 36;

    public static final int BUTTON_PREVIOUS_PAGE = 0;
    public static final int BUTTON_NEXT_PAGE = 1;

    public static final int DATA_PAGE = 0;

    public static final int GRID_X = 8;
    public static final int GRID_Y = 18;
    public static final int INVENTORY_Y = 140;
    public static final int HOTBAR_Y = 198;

    private final LargeBronzeVaultBlockEntity vault;
    private final SimpleContainerData data = new SimpleContainerData(1);

    public LargeBronzeVaultMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveVault(playerInventory, pos));
    }

    private static LargeBronzeVaultBlockEntity resolveVault(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof LargeBronzeVaultBlockEntity vault ? vault : null;
    }

    public LargeBronzeVaultMenu(int windowId, Inventory playerInventory, LargeBronzeVaultBlockEntity vault) {
        super(ModMenus.LARGE_BRONZE_VAULT.get(), windowId);
        this.vault = vault;
        MoltaItemInventory handler = vault != null ? vault.getInventory()
                : new MoltaItemInventory(LargeBronzeVaultBlockEntity.TOTAL_SLOTS);
        addDataSlots(data);
        PagedHandler paged = new PagedHandler(handler);
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new DirtyMarkingSlot(vault, paged, row * 9 + col,
                        GRID_X + col * 18, GRID_Y + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col,
                        GRID_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, GRID_X + col * 18, HOTBAR_Y));
        }
    }

    public LargeBronzeVaultBlockEntity vault() {
        return vault;
    }

    public int page() {
        return Math.max(0, Math.min(PAGE_COUNT - 1, data.get(DATA_PAGE)));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_PREVIOUS_PAGE && id != BUTTON_NEXT_PAGE) {
            return false;
        }
        int next = id == BUTTON_PREVIOUS_PAGE ? page() - 1 : page() + 1;
        data.set(DATA_PAGE, Math.max(0, Math.min(PAGE_COUNT - 1, next)));
        sendAllDataToRemote();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = vault;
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
        if (index < SLOTS_PER_PAGE) {
            if (!moveItemStackTo(stack, SLOTS_PER_PAGE, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, SLOTS_PER_PAGE, false)) {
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

    /** 54-slot modifiable window onto one page of the 540-slot handler. */
    private final class PagedHandler implements MoltaItemHandlerModifiable {
        private final MoltaItemHandlerModifiable delegate;

        private PagedHandler(MoltaItemHandlerModifiable delegate) {
            this.delegate = delegate;
        }

        private int global(int slot) {
            return page() * SLOTS_PER_PAGE + slot;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            delegate.setStackInSlot(global(slot), stack);
        }

        @Override
        public int getSlots() {
            return SLOTS_PER_PAGE;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return delegate.getStackInSlot(global(slot));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return delegate.insertItem(global(slot), stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return delegate.extractItem(global(slot), amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return delegate.getSlotLimit(global(slot));
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return delegate.isItemValid(global(slot), stack);
        }
    }
}
