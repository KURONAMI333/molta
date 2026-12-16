package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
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
 * Magma Core menu. Slots match {@code magma_core_gui.png}: forge inputs
 * (71,23) (89,23) (107,23), output (89,51). Synced values via
 * {@link IntSplitContainerData}: [steam in, geothermal fuel, coolant, water,
 * superheated steam out, temperature K, stateCode, forgeProgress,
 * forgeDuration, scramCooldownTicks].
 */
public class MagmaCoreMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 4;
    public static final int[][] INPUT_SLOTS = {{71, 23}, {89, 23}, {107, 23}};
    public static final int OUTPUT_SLOT_X = 89;
    public static final int OUTPUT_SLOT_Y = 51;
    public static final int DATA_COUNT = 10;

    private final MagmaCoreBlockEntity core;
    private final IntSplitContainerData data = new IntSplitContainerData(DATA_COUNT);

    public MagmaCoreMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveCore(playerInventory, pos));
    }

    private static MagmaCoreBlockEntity resolveCore(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof MagmaCoreBlockEntity core ? core : null;
    }

    public MagmaCoreMenu(int windowId, Inventory playerInventory, MagmaCoreBlockEntity core) {
        super(ModMenus.MAGMA_CORE.get(), windowId);
        this.core = core;
        ItemStackHandler inventory = core != null ? core.getInventory() : new ItemStackHandler(MACHINE_SLOTS);
        for (int i = 0; i < INPUT_SLOTS.length; i++) {
            addSlot(new SlotItemHandler(inventory, i, INPUT_SLOTS[i][0], INPUT_SLOTS[i][1]));
        }
        addSlot(new SlotItemHandler(inventory, 3, OUTPUT_SLOT_X, OUTPUT_SLOT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
        refreshFromCore();
    }

    public MagmaCoreBlockEntity core() {
        return core;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromCore() {
        if (core == null) {
            return;
        }
        data.setValue(0, core.getSteamAmount());
        data.setValue(1, core.getFuelAmount());
        data.setValue(2, core.getCoolantAmount());
        data.setValue(3, core.getWaterAmount());
        data.setValue(4, core.getOutputAmount());
        data.setValue(5, core.getMaxTempK());
        data.setValue(6, core.stateCode());
        data.setValue(7, core.getForgeProgress());
        data.setValue(8, Math.max(1, core.getForgeDuration()));
        data.setValue(9, core.getScramCooldownTicks());
    }

    @Override
    public void broadcastChanges() {
        refreshFromCore();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = core;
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
