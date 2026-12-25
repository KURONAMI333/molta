package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;
import com.kuronami.molta.transfer.MoltaSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Steam digester menu (7 machine slots). Coordinates mirror
 * {@code DistillationAlembicMenu} with a stacked second output slot:
 * inputs (49,26)/(49,46), modules (151,16/35/54), outputs (102,26)/(102,46).
 * Synced values via {@link IntSplitContainerData}:
 * [steam, progress, effectiveTicks, inputFluid, outputFluid, gateOrdinal,
 *  requiredMinBarX10, requiredMaxBarX10].
 */
public class SteamDigesterMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 7;
    public static final int[][] INPUT_SLOTS = {{49, 26}, {49, 46}};
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int[][] OUTPUT_SLOTS = {{102, 26}, {102, 46}};

    private final SteamDigesterBlockEntity digester;
    private final IntSplitContainerData data = new IntSplitContainerData(8);

    public SteamDigesterMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveDigester(playerInventory, pos));
    }

    private static SteamDigesterBlockEntity resolveDigester(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamDigesterBlockEntity digester ? digester : null;
    }

    public SteamDigesterMenu(int windowId, Inventory playerInventory, SteamDigesterBlockEntity digester) {
        super(ModMenus.STEAM_DIGESTER.get(), windowId);
        this.digester = digester;
        MoltaItemInventory source = digester != null ? digester.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        addSlot(new MoltaSlot(source, SteamDigesterBlockEntity.PRIMARY_INPUT_SLOT,
                INPUT_SLOTS[0][0], INPUT_SLOTS[0][1]));
        addSlot(new MoltaSlot(source, SteamDigesterBlockEntity.SECONDARY_INPUT_SLOT,
                INPUT_SLOTS[1][0], INPUT_SLOTS[1][1]));
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(source, 2 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
        }
        addSlot(new MoltaSlot(source, SteamDigesterBlockEntity.PRIMARY_OUTPUT_SLOT,
                OUTPUT_SLOTS[0][0], OUTPUT_SLOTS[0][1]) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addSlot(new MoltaSlot(source, SteamDigesterBlockEntity.SECONDARY_OUTPUT_SLOT,
                OUTPUT_SLOTS[1][0], OUTPUT_SLOTS[1][1]) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromDigester();
    }

    public SteamDigesterBlockEntity digester() {
        return digester;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromDigester() {
        if (digester == null) {
            return;
        }
        data.setValue(0, digester.getSteamAmount());
        data.setValue(1, digester.getProgress());
        data.setValue(2, digester.getEffectiveTicks());
        data.setValue(3, digester.getInputFluidAmount());
        data.setValue(4, digester.getOutputAmount());
        data.setValue(5, digester.getPressureGateState().ordinal());
        data.setValue(6, Math.round(digester.getRequiredMinBar() * 10.0F));
        data.setValue(7, Math.round(digester.getRequiredMaxBar() * 10.0F));
    }

    @Override
    public void broadcastChanges() {
        refreshFromDigester();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = digester;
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
        } else if (!moveItemStackTo(stack, 0, SteamDigesterBlockEntity.PRIMARY_OUTPUT_SLOT, false)) {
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
