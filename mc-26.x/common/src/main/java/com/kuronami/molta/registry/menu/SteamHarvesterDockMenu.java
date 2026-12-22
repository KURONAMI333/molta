package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;

/**
 * Steam harvester dock menu. The 5x3 harvest buffer is drawn at (34,18)
 * through (122,70) in {@code steam_dock_gui.png}; the steam bar sits at
 * (12,18). Synced values via {@link IntSplitContainerData}:
 * [steamMb, active].
 */
public class SteamHarvesterDockMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = SteamHarvesterDockBlockEntity.BUFFER_SLOTS;
    public static final int GRID_X = 34;
    public static final int GRID_Y = 18;
    public static final int GRID_COLS = 5;
    public static final int GRID_ROWS = 3;
    public static final int STEAM_BAR_X = 12;
    public static final int STEAM_BAR_Y = 18;

    private final SteamHarvesterDockBlockEntity dock;
    private final IntSplitContainerData data = new IntSplitContainerData(2);

    /** Client-side constructor used by the menu type factory: resolves the dock from the packet pos. */
    public SteamHarvesterDockMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveDock(playerInventory, pos));
    }

    private static SteamHarvesterDockBlockEntity resolveDock(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamHarvesterDockBlockEntity dock ? dock : null;
    }

    /** Server-side constructor used by the block entity's MenuProvider. */
    public SteamHarvesterDockMenu(int windowId, Inventory playerInventory,
            SteamHarvesterDockBlockEntity dock) {
        super(ModMenus.STEAM_HARVESTER_DOCK.get(), windowId);
        this.dock = dock;
        MoltaItemInventory buffer = dock != null ? dock.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        for (int row = 0; row < GRID_ROWS; row++) {
            for (int col = 0; col < GRID_COLS; col++) {
                // Harvest buffer: output only, the player takes the crop out of it.
                addSlot(new DirtyMarkingSlot(dock, buffer, row * GRID_COLS + col,
                        GRID_X + col * 18, GRID_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }
        // Player inventory: main rows y=84/102/120, hotbar row y=142, x=8 + 18*i.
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

    public SteamHarvesterDockBlockEntity dock() {
        return dock;
    }

    public IntSplitContainerData data() {
        return data;
    }

    /** Refreshes the synced values from the dock (server side each tick). */
    public void refreshFromDock() {
        if (dock == null) {
            return;
        }
        data.setValue(0, dock.getSteamAmount());
        data.setValue(1, dock.isActive() ? 1 : 0);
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
            // Buffer -> player inventory.
            if (!moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // The harvest buffer takes no items from the player.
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
