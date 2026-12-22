package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamRollerBlockEntity;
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
 * Steam roller menu. Slots match {@code steam_machine_gui.png} exactly:
 * input (51,35), outputs (109,35)/(129,35), modules (151,18/38/58). Synced
 * values via {@link IntSplitContainerData}: [steam, progress, effectiveTicks].
 */
public class SteamRollerMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 6;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final SteamRollerBlockEntity roller;
    private final IntSplitContainerData data = new IntSplitContainerData(3);

    public SteamRollerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveRoller(playerInventory, pos));
    }

    private static SteamRollerBlockEntity resolveRoller(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamRollerBlockEntity roller ? roller : null;
    }

    public SteamRollerMenu(int windowId, Inventory playerInventory, SteamRollerBlockEntity roller) {
        super(ModMenus.STEAM_ROLLER.get(), windowId);
        this.roller = roller;
        if (roller != null) {
            addSlot(new MoltaSlot(roller.getInventory(), 0, 51, 35));
            addSlot(new MoltaSlot(roller.getInventory(), 1, 109, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new MoltaSlot(roller.getInventory(), 2, 129, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(roller.getInventory(), 3 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            addSlot(new MoltaSlot(dummy, 0, 51, 35));
            addSlot(new MoltaSlot(dummy, 1, 109, 35));
            addSlot(new MoltaSlot(dummy, 2, 129, 35));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, 3 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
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
        refreshFromRoller();
    }

    public SteamRollerBlockEntity roller() {
        return roller;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromRoller() {
        if (roller == null) {
            return;
        }
        data.setValue(0, roller.getSteamAmount());
        data.setValue(1, roller.getProgress());
        data.setValue(2, roller.getEffectiveTicks());
    }

    @Override
    public void broadcastChanges() {
        refreshFromRoller();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = roller;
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
