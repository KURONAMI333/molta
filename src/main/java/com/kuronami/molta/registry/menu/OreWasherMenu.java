package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class OreWasherMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 7;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final OreWasherBlockEntity machine;
    private final IntSplitContainerData data = new IntSplitContainerData(4);

    public OreWasherMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveMachine(playerInventory, pos));
    }

    private static OreWasherBlockEntity resolveMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof OreWasherBlockEntity machine ? machine : null;
    }

    public OreWasherMenu(int windowId, Inventory playerInventory, OreWasherBlockEntity machine) {
        super(ModMenus.ORE_WASHER.get(), windowId);
        this.machine = machine;
        if (machine != null) {
            addSlot(new SlotItemHandler(machine.getInventory(), 0, 51, 36));
            addSlot(new SlotItemHandler(machine.getInventory(), 1, 102, 26) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new SlotItemHandler(machine.getInventory(), 2, 102, 46) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new SlotItemHandler(machine.getInventory(), 3, 122, 46) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new SlotItemHandler(machine.getInventory(), 4, 151, 18));
            addSlot(new SlotItemHandler(machine.getInventory(), 5, 151, 38));
            addSlot(new SlotItemHandler(machine.getInventory(), 6, 151, 58));
        } else {
            ItemStackHandler dummy = new ItemStackHandler(MACHINE_SLOTS);
            addSlot(new SlotItemHandler(dummy, 0, 51, 36));
            addSlot(new SlotItemHandler(dummy, 1, 102, 26));
            addSlot(new SlotItemHandler(dummy, 2, 102, 46));
            addSlot(new SlotItemHandler(dummy, 3, 122, 46));
            addSlot(new SlotItemHandler(dummy, 4, 151, 18));
            addSlot(new SlotItemHandler(dummy, 5, 151, 38));
            addSlot(new SlotItemHandler(dummy, 6, 151, 58));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromMachine();
    }

    public OreWasherBlockEntity machine() {
        return machine;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromMachine() {
        if (machine == null) {
            return;
        }
        data.setValue(0, machine.getSteamAmount());
        data.setValue(1, machine.getWaterAmount());
        data.setValue(2, machine.getProgress());
        data.setValue(3, machine.getEffectiveTicks());
    }

    @Override
    public void broadcastChanges() {
        refreshFromMachine();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = machine;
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
