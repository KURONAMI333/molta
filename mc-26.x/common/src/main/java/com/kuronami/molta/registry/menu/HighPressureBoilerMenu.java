package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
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
 * High-pressure boiler menu. Slots match {@code high_pressure_boiler_gui.png}:
 * fuel (59,53), modules (151,18/38/58). Synced values via
 * {@link IntSplitContainerData}: [water, steam, burnMb, burnInitialMb, mode, overdriveBypass].
 * Button 0 toggles normal/superheated steam; button 1 toggles the overdrive bypass.
 */
public class HighPressureBoilerMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 4;
    public static final int SLOT_FUEL_X = 59;
    public static final int SLOT_FUEL_Y = 53;
    public static final int SLOT_OUTPUT_X = 132;
    public static final int SLOT_OUTPUT_Y = 53;
    /** Menu index of the container-output slot (after fuel + 3 modules). */
    public static final int OUTPUT_INDEX = MACHINE_SLOTS;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final HighPressureBoilerBlockEntity boiler;
    private final IntSplitContainerData data = new IntSplitContainerData(6);

    public HighPressureBoilerMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveBoiler(playerInventory, pos));
    }

    private static HighPressureBoilerBlockEntity resolveBoiler(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof HighPressureBoilerBlockEntity boiler ? boiler : null;
    }

    public HighPressureBoilerMenu(int windowId, Inventory playerInventory, HighPressureBoilerBlockEntity boiler) {
        super(ModMenus.HIGH_PRESSURE_BOILER.get(), windowId);
        this.boiler = boiler;
        MoltaItemInventory inv = boiler != null ? boiler.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        MoltaItemInventory out = boiler != null ? boiler.getContainerOutput() : new MoltaItemInventory(1);
        addSlot(new MoltaSlot(inv, 0, SLOT_FUEL_X, SLOT_FUEL_Y));
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(inv, 1 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
        }
        addSlot(SteamBoilerMenu.outputSlot(out, SLOT_OUTPUT_X, SLOT_OUTPUT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromBoiler();
    }

    public HighPressureBoilerBlockEntity boiler() {
        return boiler;
    }

    public IntSplitContainerData data() {
        return data;
    }

    /** Mode value: 0 = normal steam, 1 = superheated steam. */
    public int mode() {
        return data.value(4);
    }

    public void refreshFromBoiler() {
        if (boiler == null) {
            return;
        }
        data.setValue(0, boiler.getWaterAmount());
        data.setValue(1, boiler.getSteamAmount());
        data.setValue(2, boiler.getBurnMb());
        data.setValue(3, boiler.getBurnInitialMb());
        data.setValue(4, boiler.isSuperheated() ? 1 : 0);
        data.setValue(5, boiler.isOverdriveBypass() ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (boiler == null || player.level().isClientSide()) {
            return false;
        }
        if (id == 0) {
            boiler.toggleSuperheated();
            return true;
        }
        if (id == 1) {
            boiler.toggleOverdriveBypass();
            return true;
        }
        return false;
    }

    @Override
    public void broadcastChanges() {
        refreshFromBoiler();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = boiler;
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
        if (index <= OUTPUT_INDEX) {
            if (!moveItemStackTo(stack, OUTPUT_INDEX + 1, slots.size(), true)) {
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
