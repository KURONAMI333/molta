package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Steam boiler menu. Slots match the frames drawn in {@code steam_boiler_gui.png}:
 * fuel (55,46), upgrade modules (151,17/37/57). Synced values via
 * {@link IntSplitContainerData}: [water, steam, burnTime, burnDuration].
 */
public class SteamBoilerMenu extends AbstractContainerMenu {
    public static final int SLOT_FUEL_X = 55;
    public static final int SLOT_FUEL_Y = 46;
    public static final int[][] MODULE_SLOTS = {{151, 17}, {151, 37}, {151, 57}};

    private final SteamBoilerBlockEntity boiler;
    private final IntSplitContainerData data = new IntSplitContainerData(4);

    /** Client-side constructor used by the menu type factory: resolves the boiler from the packet pos. */
    public SteamBoilerMenu(int windowId, Inventory playerInventory, net.minecraft.core.BlockPos pos) {
        this(windowId, playerInventory, resolveBoiler(playerInventory, pos));
    }

    private static SteamBoilerBlockEntity resolveBoiler(Inventory playerInventory,
            net.minecraft.core.BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamBoilerBlockEntity boiler ? boiler : null;
    }

    /** Server-side constructor used by the block entity's MenuProvider. */
    public SteamBoilerMenu(int windowId, Inventory playerInventory, SteamBoilerBlockEntity boiler) {
        super(ModMenus.STEAM_BOILER.get(), windowId);
        this.boiler = boiler;
        if (boiler != null) {
            addSlot(new SlotItemHandler(boiler.getInventory(), 0, SLOT_FUEL_X, SLOT_FUEL_Y));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new SlotItemHandler(boiler.getInventory(), 1 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            ItemStackHandler dummy = new ItemStackHandler(4);
            addSlot(new SlotItemHandler(dummy, 0, SLOT_FUEL_X, SLOT_FUEL_Y));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new SlotItemHandler(dummy, 1 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        }
        // Player inventory: hotbar row y=142, main rows y=84/102/120, x=8 + 18*i.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromBoiler();
    }

    public SteamBoilerBlockEntity boiler() {
        return boiler;
    }

    public IntSplitContainerData data() {
        return data;
    }

    /** Refreshes the synced values from the block entity (server side each tick). */
    public void refreshFromBoiler() {
        if (boiler == null) {
            return;
        }
        data.setValue(0, boiler.getWaterAmount());
        data.setValue(1, boiler.getSteamAmount());
        data.setValue(2, boiler.getBurnTime());
        data.setValue(3, boiler.getBurnDuration());
    }

    @Override
    public void broadcastChanges() {
        refreshFromBoiler();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = boiler;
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
        if (index < 4) {
            if (!moveItemStackTo(stack, 4, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 4, false)) {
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
