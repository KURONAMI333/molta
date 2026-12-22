package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

/**
 * Steam boiler menu. Slots match the frames drawn in {@code steam_boiler_gui.png}:
 * fuel (55,46), upgrade modules (151,17/37/57). Synced values via
 * {@link IntSplitContainerData}: [water, steam, burnTime, burnDuration, overdriveBypass].
 * Button 0 toggles the overdrive bypass.
 */
public class SteamBoilerMenu extends AbstractContainerMenu {
    public static final int SLOT_FUEL_X = 55;
    public static final int SLOT_FUEL_Y = 46;
    public static final int SLOT_OUTPUT_X = 114;
    public static final int SLOT_OUTPUT_Y = 46;
    /** Menu index of the container-output slot (after fuel + 3 modules). */
    public static final int OUTPUT_INDEX = 4;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};

    private final SteamBoilerBlockEntity boiler;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    /** Client-side constructor used by the menu type factory: resolves the boiler from the packet pos. */
    public SteamBoilerMenu(int windowId, Inventory playerInventory, net.minecraft.core.BlockPos pos) {
        this(windowId, playerInventory, resolveBoiler(playerInventory, pos));
    }

    private static SteamBoilerBlockEntity resolveBoiler(Inventory playerInventory,
            net.minecraft.core.BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamBoilerBlockEntity boiler ? boiler : null;
    }

    /** Server-side constructor used by the block entity's MenuProvider. */
    public SteamBoilerMenu(int windowId, Inventory playerInventory, SteamBoilerBlockEntity boiler) {
        super(ModMenus.STEAM_BOILER.get(), windowId);
        this.boiler = boiler;
        MoltaItemInventory inv = boiler != null ? boiler.getInventory() : new MoltaItemInventory(4);
        MoltaItemInventory out = boiler != null ? boiler.getContainerOutput() : new MoltaItemInventory(1);
        addSlot(new MoltaSlot(inv, 0, SLOT_FUEL_X, SLOT_FUEL_Y));
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(inv, 1 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
        }
        addSlot(outputSlot(out, SLOT_OUTPUT_X, SLOT_OUTPUT_Y));
        // Player inventory: hotbar row y=142, main rows y=84/102/120, x=8 + 18*i.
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

    /** Container-output slot: display/extraction only, never accepts placement. */
    static Slot outputSlot(MoltaItemInventory handler, int x, int y) {
        return new MoltaSlot(handler, 0, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    public SteamBoilerBlockEntity boiler() {
        return boiler;
    }

    public IntSplitContainerData data() {
        return data;
    }

    /** Refreshes the synced values from the block entity (server side each tick). */
    public void refreshFromBoiler() {
        if (boiler == null) {
            return;
        }
        data.setValue(0, boiler.getWaterAmount());
        data.setValue(1, boiler.getSteamAmount());
        data.setValue(2, boiler.getBurnTime());
        data.setValue(3, boiler.getBurnDuration());
        data.setValue(4, boiler.isOverdriveBypass() ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && boiler != null && !player.level().isClientSide()) {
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
        } else if (!moveItemStackTo(stack, 0, OUTPUT_INDEX, false)) {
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
