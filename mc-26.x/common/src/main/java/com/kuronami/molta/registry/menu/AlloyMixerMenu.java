package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.AlloyMixerBlockEntity;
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
 * Alloy mixer menu. Slots match {@code alloy_mixer_gui.png}: modules only
 * (151,18/38/58). Synced values via {@link IntSplitContainerData}:
 * [steam, progress, effectiveTicks, inputA, inputB, output].
 */
public class AlloyMixerMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 3;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final AlloyMixerBlockEntity mixer;
    private final IntSplitContainerData data = new IntSplitContainerData(6);

    public AlloyMixerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveMixer(playerInventory, pos));
    }

    private static AlloyMixerBlockEntity resolveMixer(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof AlloyMixerBlockEntity mixer ? mixer : null;
    }

    public AlloyMixerMenu(int windowId, Inventory playerInventory, AlloyMixerBlockEntity mixer) {
        super(ModMenus.ALLOY_MIXER.get(), windowId);
        this.mixer = mixer;
        MoltaItemInventory backing = mixer != null ? mixer.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(backing, i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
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
        refreshFromMixer();
    }

    public AlloyMixerBlockEntity mixer() {
        return mixer;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromMixer() {
        if (mixer == null) {
            return;
        }
        data.setValue(0, mixer.getSteamAmount());
        data.setValue(1, mixer.getProgress());
        data.setValue(2, mixer.getEffectiveTicks());
        data.setValue(3, mixer.getInputAAmount());
        data.setValue(4, mixer.getInputBAmount());
        data.setValue(5, mixer.getOutputAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromMixer();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = mixer;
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
