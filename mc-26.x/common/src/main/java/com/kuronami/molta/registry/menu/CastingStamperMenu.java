package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.CastingStamperBlockEntity;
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
 * Casting stamper menu. Slots match {@code casting_stamper_gui.png}: cast
 * (61,35), output (115,35), modules (151,18/38/58). Synced values via
 * {@link IntSplitContainerData}: [steam, progress, effectiveTicks, molten].
 */
public class CastingStamperMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 5;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final CastingStamperBlockEntity stamper;
    private final IntSplitContainerData data = new IntSplitContainerData(4);

    public CastingStamperMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveStamper(playerInventory, pos));
    }

    private static CastingStamperBlockEntity resolveStamper(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof CastingStamperBlockEntity stamper ? stamper : null;
    }

    public CastingStamperMenu(int windowId, Inventory playerInventory, CastingStamperBlockEntity stamper) {
        super(ModMenus.CASTING_STAMPER.get(), windowId);
        this.stamper = stamper;
        MoltaItemInventory backing = stamper != null ? stamper.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        addSlot(new MoltaSlot(backing, 0, 61, 35));
        // Output: players may take finished items but never place into it.
        addSlot(new MoltaSlot(backing, 1, 115, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(backing, 2 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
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
        refreshFromStamper();
    }

    public CastingStamperBlockEntity stamper() {
        return stamper;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromStamper() {
        if (stamper == null) {
            return;
        }
        data.setValue(0, stamper.getSteamAmount());
        data.setValue(1, stamper.getProgress());
        data.setValue(2, stamper.getEffectiveTicks());
        data.setValue(3, stamper.getMoltenAmount());
    }

    @Override
    public void broadcastChanges() {
        refreshFromStamper();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = stamper;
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
