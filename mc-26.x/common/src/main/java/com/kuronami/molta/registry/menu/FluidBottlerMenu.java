package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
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
 * Fluid bottler menu. Slots match {@code fluid_bottler_gui.png}: input
 * (58,35), output (108,35), modules (151,16/35/54). Synced values via
 * {@link IntSplitContainerData}: [steam, fluid, progress, effectiveTicks, drainMode].
 */
public class FluidBottlerMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 5;
    private static final int INPUT_SLOT = 0;
    private static final int MODULE_SLOT_START = 2;
    public static final int INPUT_X = 58;
    public static final int INPUT_Y = 35;
    public static final int OUTPUT_X = 108;
    public static final int OUTPUT_Y = 35;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int BUTTON_TOGGLE_MODE = 0;

    private final FluidBottlerBlockEntity bottler;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    public FluidBottlerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveBottler(playerInventory, pos));
    }

    private static FluidBottlerBlockEntity resolveBottler(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof FluidBottlerBlockEntity bottler ? bottler : null;
    }

    public FluidBottlerMenu(int windowId, Inventory playerInventory, FluidBottlerBlockEntity bottler) {
        super(ModMenus.FLUID_BOTTLER.get(), windowId);
        this.bottler = bottler;
        if (bottler != null) {
            addSlot(new MoltaSlot(bottler.getInventory(), 0, INPUT_X, INPUT_Y));
            addSlot(new MoltaSlot(bottler.getInventory(), 1, OUTPUT_X, OUTPUT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(bottler.getInventory(), 2 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            addSlot(new MoltaSlot(dummy, 0, INPUT_X, INPUT_Y));
            addSlot(new MoltaSlot(dummy, 1, OUTPUT_X, OUTPUT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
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
        refreshFromBottler();
    }

    public FluidBottlerBlockEntity bottler() {
        return bottler;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromBottler() {
        if (bottler == null) {
            return;
        }
        data.setValue(0, bottler.getSteamAmount());
        data.setValue(1, bottler.getFluidAmount());
        data.setValue(2, bottler.getProgress());
        data.setValue(3, bottler.getEffectiveTicks());
        data.setValue(4, bottler.isDrainMode() ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_MODE && bottler != null) {
            bottler.toggleDrainMode();
            refreshFromBottler();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public void broadcastChanges() {
        refreshFromBottler();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = bottler;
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
            boolean moved;
            if (stack.is(ModItems.MACHINE_UPGRADE_MODULES)) {
                moved = moveItemStackTo(stack, MODULE_SLOT_START, MACHINE_SLOTS, false);
            } else {
                moved = moveItemStackTo(stack, INPUT_SLOT, INPUT_SLOT + 1, false);
            }
            if (!moved) {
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
