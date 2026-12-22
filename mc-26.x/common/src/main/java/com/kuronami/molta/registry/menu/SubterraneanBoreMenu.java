package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SubterraneanBoreBlockEntity;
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
 * Subterranean bore menu. Slots match {@code subterranean_bore_gui.png}:
 * drill head in its own large frame at (38,35), outputs 4x3 at
 * (64/82/100/118, 17/35/53), modules (151,16/35) matching the block entity's
 * two upgrade slots. Synced values via {@link IntSplitContainerData}:
 * [steam, progress, effectiveTicks, bedrockBand, drillLevel].
 */
public class SubterraneanBoreMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = SubterraneanBoreBlockEntity.TOTAL_SLOTS;
    public static final int DRILL_SLOT_INDEX = SubterraneanBoreBlockEntity.DRILL_SLOT;
    public static final int[][] OUTPUT_SLOTS = {
            {64, 17}, {82, 17}, {100, 17}, {118, 17},
            {64, 35}, {82, 35}, {100, 35}, {118, 35},
            {64, 53}, {82, 53}, {100, 53}, {118, 53}};
    public static final int[] OUTPUT_SLOT_INDICES = SubterraneanBoreBlockEntity.OUTPUT_SLOTS;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}};
    public static final int[][] DRILL_SLOT = {{38, 35}};

    private final SubterraneanBoreBlockEntity bore;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    public SubterraneanBoreMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveBore(playerInventory, pos));
    }

    private static SubterraneanBoreBlockEntity resolveBore(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SubterraneanBoreBlockEntity bore ? bore : null;
    }

    public SubterraneanBoreMenu(int windowId, Inventory playerInventory, SubterraneanBoreBlockEntity bore) {
        super(ModMenus.SUBTERRANEAN_BORE.get(), windowId);
        this.bore = bore;
        if (bore != null) {
            for (int i = 0; i < OUTPUT_SLOTS.length; i++) {
                addSlot(new MoltaSlot(bore.getInventory(), OUTPUT_SLOT_INDICES[i],
                        OUTPUT_SLOTS[i][0], OUTPUT_SLOTS[i][1]) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(bore.getInventory(), 9 + i,
                        MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(bore.getInventory(), DRILL_SLOT_INDEX,
                    DRILL_SLOT[0][0], DRILL_SLOT[0][1]));
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(MACHINE_SLOTS);
            for (int i = 0; i < OUTPUT_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, OUTPUT_SLOT_INDICES[i],
                        OUTPUT_SLOTS[i][0], OUTPUT_SLOTS[i][1]));
            }
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, 9 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
            addSlot(new MoltaSlot(dummy, DRILL_SLOT_INDEX, DRILL_SLOT[0][0], DRILL_SLOT[0][1]));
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
        refreshFromBore();
    }

    public SubterraneanBoreBlockEntity bore() {
        return bore;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromBore() {
        if (bore == null) {
            return;
        }
        data.setValue(0, bore.getSteamAmount());
        data.setValue(1, bore.getProgress());
        data.setValue(2, bore.getEffectiveTicks());
        data.setValue(3, bore.getBedrockBandFlag());
        data.setValue(4, bore.getDrillTierLevel());
    }

    @Override
    public void broadcastChanges() {
        refreshFromBore();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = bore;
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
