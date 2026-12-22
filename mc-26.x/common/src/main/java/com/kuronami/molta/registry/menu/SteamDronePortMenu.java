package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;

/**
 * Steam drone port menu. Slots match {@code steam_drone_port_gui.png}:
 * 6x3 cargo grid at (48,26)..(138,62), player inventory at y=97 and hotbar
 * at y=155. Synced values via {@link IntSplitContainerData}: [steam,
 * cargoFluid, hasTarget, targetX, targetY, targetZ, droneActive].
 */
public class SteamDronePortMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = SteamDronePortBlockEntity.INVENTORY_SLOTS;
    public static final int CARGO_COLS = 6;
    public static final int CARGO_ROWS = 3;
    public static final int CARGO_X0 = 48;
    public static final int CARGO_Y0 = 26;
    public static final int CARGO_STEP = 18;
    public static final int PLAYER_INV_Y = 97;
    public static final int HOTBAR_Y = 155;
    public static final int SYNCED_VALUES = 7;

    private final SteamDronePortBlockEntity port;
    private final IntSplitContainerData data = new IntSplitContainerData(SYNCED_VALUES);

    public SteamDronePortMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolvePort(playerInventory, pos));
    }

    private static SteamDronePortBlockEntity resolvePort(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamDronePortBlockEntity port ? port : null;
    }

    public SteamDronePortMenu(int windowId, Inventory playerInventory, SteamDronePortBlockEntity port) {
        super(ModMenus.STEAM_DRONE_PORT.get(), windowId);
        this.port = port;
        if (port != null) {
            addCargoSlots(port.getInventory());
        } else {
            addCargoSlots(new MoltaItemInventory(MACHINE_SLOTS) {
                @Override
                public boolean isItemValid(int slot, ItemStack stack) {
                    if (stack.has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA)) {
                        return false;
                    }
                    return stack.getItem().canFitInsideContainerItems() && super.isItemValid(slot, stack);
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, HOTBAR_Y));
        }
        addDataSlots(data);
        refreshFromPort();
    }

    private void addCargoSlots(MoltaItemInventory handler) {
        for (int row = 0; row < CARGO_ROWS; row++) {
            for (int col = 0; col < CARGO_COLS; col++) {
                int slot = row * CARGO_COLS + col;
                addSlot(new DirtyMarkingSlot(port, handler, slot,
                        CARGO_X0 + col * CARGO_STEP, CARGO_Y0 + row * CARGO_STEP));
            }
        }
    }

    public SteamDronePortBlockEntity port() {
        return port;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromPort() {
        if (port == null) {
            return;
        }
        data.setValue(0, port.getSteamAmount());
        data.setValue(1, port.getCargoFluidAmount());
        BlockPos target = port.getTargetPos();
        data.setValue(2, target != null ? 1 : 0);
        data.setValue(3, target != null ? target.getX() : 0);
        data.setValue(4, target != null ? target.getY() : 0);
        data.setValue(5, target != null ? target.getZ() : 0);
        data.setValue(6, port.hasActiveDrone() ? 1 : 0);
    }

    @Override
    public void broadcastChanges() {
        refreshFromPort();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = port;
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
