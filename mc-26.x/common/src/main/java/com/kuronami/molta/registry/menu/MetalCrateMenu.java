package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.block.MetalCrateBlock;
import com.kuronami.molta.registry.blockentity.MetalCrateBlockEntity;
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
 * Metal crate menu: a 9x6 page of the crate inventory (cast iron has one
 * page, bronze two). The page and page count travel as synced data slots;
 * {@link #clickMenuButton} switches pages on bronze crates, and shift-clicking
 * from the player inventory fills the current page first, then the others.
 */
public class MetalCrateMenu extends AbstractContainerMenu {
    public static final int SLOTS_PER_PAGE = MetalCrateBlockEntity.SLOTS_PER_PAGE;
    public static final int PLAYER_SLOTS = 36;

    public static final int BUTTON_PREVIOUS_PAGE = 0;
    public static final int BUTTON_NEXT_PAGE = 1;

    public static final int DATA_PAGE = 0;
    public static final int DATA_PAGE_COUNT = 1;

    public static final int GRID_X = 8;
    public static final int GRID_Y = 18;
    public static final int INVENTORY_Y = 140;
    public static final int HOTBAR_Y = 198;

    private final MetalCrateBlockEntity crate;
    private final SimpleContainerData data = new SimpleContainerData(2);
    private final PagedHandler paged;

    public MetalCrateMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveCrate(playerInventory, pos));
    }

    private static MetalCrateBlockEntity resolveCrate(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof MetalCrateBlockEntity crate ? crate : null;
    }

    public MetalCrateMenu(int windowId, Inventory playerInventory, MetalCrateBlockEntity crate) {
        super(ModMenus.METAL_CRATE.get(), windowId);
        this.crate = crate;
        int pageCount = crate != null ? crate.pageCount() : 1;
        MoltaItemInventory handler = crate != null ? crate.getInventory()
                : new MoltaItemInventory(SLOTS_PER_PAGE * MetalCrateBlock.Tier.BRONZE.pageCount());
        data.set(DATA_PAGE, 0);
        data.set(DATA_PAGE_COUNT, pageCount);
        addDataSlots(data);
        this.paged = new PagedHandler(handler);
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new DirtyMarkingSlot(crate, paged, row * 9 + col,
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

    public MetalCrateBlockEntity crate() {
        return crate;
    }

    public int pageCount() {
        int synced = data.get(DATA_PAGE_COUNT);
        if (synced > 0) {
            return synced;
        }
        return crate != null ? Math.max(1, crate.pageCount()) : 1;
    }

    public int page() {
        return Math.max(0, Math.min(pageCount() - 1, data.get(DATA_PAGE)));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (pageCount() <= 1) {
            return false;
        }
        if (id != BUTTON_PREVIOUS_PAGE && id != BUTTON_NEXT_PAGE) {
            return false;
        }
        int next = id == BUTTON_PREVIOUS_PAGE ? page() - 1 : page() + 1;
        data.set(DATA_PAGE, Math.max(0, Math.min(pageCount() - 1, next)));
        sendAllDataToRemote();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = crate;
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
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index < SLOTS_PER_PAGE) {
            if (!moveItemStackTo(stack, SLOTS_PER_PAGE, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            moveItemStackTo(stack, 0, SLOTS_PER_PAGE, false);
            if (!stack.isEmpty() && pageCount() > 1) {
                int currentPage = page();
                for (int p = 0; p < pageCount() && !stack.isEmpty(); p++) {
                    if (p == currentPage) {
                        continue;
                    }
                    paged.setPageOverride(p);
                    try {
                        moveItemStackTo(stack, 0, SLOTS_PER_PAGE, false);
                    } finally {
                        paged.setPageOverride(-1);
                    }
                }
            }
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

    /** 54-slot modifiable window onto one page of the crate handler. */
    private final class PagedHandler implements MoltaItemHandlerModifiable {
        private final MoltaItemHandlerModifiable delegate;
        private int pageOverride = -1;

        private PagedHandler(MoltaItemHandlerModifiable delegate) {
            this.delegate = delegate;
        }

        private void setPageOverride(int page) {
            this.pageOverride = page;
        }

        private int global(int slot) {
            int activePage = pageOverride >= 0 ? pageOverride : page();
            return activePage * SLOTS_PER_PAGE + slot;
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
