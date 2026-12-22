package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.QuenchingBathBlockEntity;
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
 * Quenching bath menu. Slots match {@code quenching_bath_gui.png}: input
 * (51,36), output (105,36), modules (151,18/38/58). Synced values via
 * {@link IntSplitContainerData}: [steam, progress, effectiveTicks, quenchFluid].
 */
public class QuenchingBathMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 5;
    public static final int INPUT_X = 51;
    public static final int INPUT_Y = 36;
    public static final int OUTPUT_X = 105;
    public static final int OUTPUT_Y = 36;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final QuenchingBathBlockEntity bath;
    private final IntSplitContainerData data = new IntSplitContainerData(4);

    public QuenchingBathMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveBath(playerInventory, pos));
    }

    private static QuenchingBathBlockEntity resolveBath(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof QuenchingBathBlockEntity bath ? bath : null;
    }

    public QuenchingBathMenu(int windowId, Inventory playerInventory, QuenchingBathBlockEntity bath) {
        super(ModMenus.QUENCHING_BATH.get(), windowId);
        this.bath = bath;
        if (bath != null) {
            addSlot(new MoltaSlot(bath.getInventory(), 0, INPUT_X, INPUT_Y));
            addSlot(new MoltaSlot(bath.getInventory(), 1, OUTPUT_X, OUTPUT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(bath.getInventory(), 2 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            addSlot(new MoltaSlot(dummy, 0, INPUT_X, INPUT_Y));
            addSlot(new MoltaSlot(dummy, 1, OUTPUT_X, OUTPUT_Y));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, 2 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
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
        refreshFromBath();
    }

    public QuenchingBathBlockEntity bath() {
        return bath;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromBath() {
        if (bath == null) {
            return;
        }
        data.setValue(0, bath.getSteamAmount());
        data.setValue(1, bath.getProgress());
        data.setValue(2, bath.getEffectiveTicks());
        data.setValue(3, bath.getQuenchFluidAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromBath();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = bath;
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
