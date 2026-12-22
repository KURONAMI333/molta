package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;

/**
 * Steam scavenger dock menu. Slots match {@code steam_dock_gui.png}: a 5x3
 * buffer grid starting at (34,18), player inventory rows at y=84/102/120 and
 * hotbar at y=142. Synced values via {@link IntSplitContainerData}: [steam].
 */
public class SteamDockMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = SteamScavengerDockBlockEntity.BUFFER_SLOTS;
    public static final int GRID_X = 34;
    public static final int GRID_Y = 18;
    public static final int GRID_COLS = 5;
    public static final int GRID_ROWS = 3;
    public static final int SLOT_STEP = 18;

    private final SteamScavengerDockBlockEntity dock;
    private final IntSplitContainerData data = new IntSplitContainerData(1);

    public SteamDockMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveDock(playerInventory, pos));
    }

    private static SteamScavengerDockBlockEntity resolveDock(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamScavengerDockBlockEntity dock ? dock : null;
    }

    public SteamDockMenu(int windowId, Inventory playerInventory, SteamScavengerDockBlockEntity dock) {
        super(ModMenus.STEAM_DOCK.get(), windowId);
        this.dock = dock;
        MoltaItemInventory inventory = dock != null ? dock.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        for (int i = 0; i < MACHINE_SLOTS; i++) {
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            addSlot(new DirtyMarkingSlot(dock, inventory, i,
                    GRID_X + col * SLOT_STEP, GRID_Y + row * SLOT_STEP));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromDock();
    }

    public SteamScavengerDockBlockEntity dock() {
        return dock;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromDock() {
        if (dock == null) {
            return;
        }
        data.setValue(0, dock.getSteamAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromDock();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = dock;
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
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, MACHINE_SLOTS, false)) {
                return ItemStack.EMPTY;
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
}
