package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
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
 * Distillation alembic menu. Slots match {@code distillation_alembic_gui.png}:
 * inputs (49,26)/(49,46), modules (151,16/35/54), item output (102,35) right
 * of the progress arrow. Synced values via {@link IntSplitContainerData}:
 * [steam, progress, effectiveTicks, inputFluid, output].
 */
public class DistillationAlembicMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 6;
    public static final int[][] INPUT_SLOTS = {{49, 26}, {49, 46}};
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int[][] OUTPUT_ITEM_SLOT = {{102, 35}};

    private final DistillationAlembicBlockEntity alembic;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    public DistillationAlembicMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveAlembic(playerInventory, pos));
    }

    private static DistillationAlembicBlockEntity resolveAlembic(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof DistillationAlembicBlockEntity alembic ? alembic : null;
    }

    public DistillationAlembicMenu(int windowId, Inventory playerInventory, DistillationAlembicBlockEntity alembic) {
        super(ModMenus.DISTILLATION_ALEMBIC.get(), windowId);
        this.alembic = alembic;
        if (alembic != null) {
            addSlot(new MoltaSlot(alembic.getInventory(), 0, INPUT_SLOTS[0][0], INPUT_SLOTS[0][1]));
            addSlot(new MoltaSlot(alembic.getInventory(), 1, INPUT_SLOTS[1][0], INPUT_SLOTS[1][1]));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(alembic.getInventory(), 2 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(alembic.getInventory(),
                    DistillationAlembicBlockEntity.OUTPUT_SLOT,
                    OUTPUT_ITEM_SLOT[0][0], OUTPUT_ITEM_SLOT[0][1]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            addSlot(new MoltaSlot(dummy, 0, INPUT_SLOTS[0][0], INPUT_SLOTS[0][1]));
            addSlot(new MoltaSlot(dummy, 1, INPUT_SLOTS[1][0], INPUT_SLOTS[1][1]));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, 2 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(dummy, DistillationAlembicBlockEntity.OUTPUT_SLOT,
                    OUTPUT_ITEM_SLOT[0][0], OUTPUT_ITEM_SLOT[0][1]));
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
        refreshFromAlembic();
    }

    public DistillationAlembicBlockEntity alembic() {
        return alembic;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromAlembic() {
        if (alembic == null) {
            return;
        }
        data.setValue(0, alembic.getSteamAmount());
        data.setValue(1, alembic.getProgress());
        data.setValue(2, alembic.getEffectiveTicks());
        data.setValue(3, alembic.getInputFluidAmount());
        data.setValue(4, alembic.getOutputAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromAlembic();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = alembic;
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
