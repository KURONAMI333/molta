package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Metal crystal grower menu. Slots match {@code metal_crystal_grower_gui.png}:
 * sample (61,36), output (113,36), modules (151,18/38/58). Synced values via
 * {@link IntSplitContainerData}: [steam, progress, effectiveTicks, catalystOil, moltenMetal].
 */
public class MetalCrystalGrowerMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 5;
    public static final int SAMPLE_X = 61;
    public static final int SAMPLE_Y = 36;
    public static final int OUTPUT_X = 113;
    public static final int OUTPUT_Y = 36;
    public static final int[][] MODULE_SLOTS = {{151, 18}, {151, 38}, {151, 58}};

    private final MetalCrystalGrowerBlockEntity grower;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    public MetalCrystalGrowerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveGrower(playerInventory, pos));
    }

    private static MetalCrystalGrowerBlockEntity resolveGrower(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof MetalCrystalGrowerBlockEntity grower ? grower : null;
    }

    public MetalCrystalGrowerMenu(int windowId, Inventory playerInventory, MetalCrystalGrowerBlockEntity grower) {
        super(ModMenus.METAL_CRYSTAL_GROWER.get(), windowId);
        this.grower = grower;
        if (grower != null) {
            addSlot(new SlotItemHandler(grower.getInventory(), 0, SAMPLE_X, SAMPLE_Y));
            addSlot(new SlotItemHandler(grower.getInventory(), 1, OUTPUT_X, OUTPUT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new SlotItemHandler(grower.getInventory(), 2 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            ItemStackHandler dummy = new ItemStackHandler(MACHINE_SLOTS);
            addSlot(new SlotItemHandler(dummy, 0, SAMPLE_X, SAMPLE_Y));
            addSlot(new SlotItemHandler(dummy, 1, OUTPUT_X, OUTPUT_Y));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new SlotItemHandler(dummy, 2 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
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
        refreshFromGrower();
    }

    public MetalCrystalGrowerBlockEntity grower() {
        return grower;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromGrower() {
        if (grower == null) {
            return;
        }
        data.setValue(0, grower.getSteamAmount());
        data.setValue(1, grower.getProgress());
        data.setValue(2, grower.getEffectiveTicks());
        data.setValue(3, grower.getCatalystOilAmount());
        data.setValue(4, grower.getMoltenMetalAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromGrower();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = grower;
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
