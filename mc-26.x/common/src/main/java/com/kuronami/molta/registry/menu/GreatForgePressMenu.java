package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

/**
 * Great forge press menu. Slots match {@code great_forge_press_gui.png}:
 * eight inputs (35/53/71/89, 21/51), output (134,35), modules
 * (151,18/38/58). Synced values via {@link IntSplitContainerData}:
 * [steam, progress, effectiveTicks].
 */
public class GreatForgePressMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 12;
    public static final int[][] INPUT_SLOTS = {
            {31, 21}, {49, 21}, {67, 21}, {85, 21},
            {31, 51}, {49, 51}, {67, 51}, {85, 51}};
    public static final int OUTPUT_X = 129;
    public static final int OUTPUT_Y = 35;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final GreatForgePressBlockEntity press;
    private final IntSplitContainerData data = new IntSplitContainerData(3);

    public GreatForgePressMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolvePress(playerInventory, pos));
    }

    private static GreatForgePressBlockEntity resolvePress(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof GreatForgePressBlockEntity press ? press : null;
    }

    public GreatForgePressMenu(int windowId, Inventory playerInventory, GreatForgePressBlockEntity press) {
        super(ModMenus.GREAT_FORGE_PRESS.get(), windowId);
        this.press = press;
        if (press != null) {
            for (int i = 0; i < INPUT_SLOTS.length; i++) {
                addSlot(new MoltaSlot(press.getInventory(), i, INPUT_SLOTS[i][0], INPUT_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(press.getInventory(), GreatForgePressBlockEntity.OUTPUT_SLOT,
                    OUTPUT_X, OUTPUT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(press.getInventory(), GreatForgePressBlockEntity.MODULE_START + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            for (int i = 0; i < INPUT_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, i, INPUT_SLOTS[i][0], INPUT_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(dummy, GreatForgePressBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, GreatForgePressBlockEntity.MODULE_START + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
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
        refreshFromPress();
    }

    public GreatForgePressBlockEntity press() {
        return press;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromPress() {
        if (press == null) {
            return;
        }
        data.setValue(0, press.getSteamAmount());
        data.setValue(1, press.getProgress());
        data.setValue(2, press.getEffectiveTicks());
    }

    @Override
    public void broadcastChanges() {
        refreshFromPress();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = press;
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
        } else if (!moveItemStackTo(stack, 0, MACHINE_SLOTS, false)) {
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
