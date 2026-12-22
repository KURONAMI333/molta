package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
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
 * Magma Core menu. Slots match {@code magma_core_gui.png}: forge inputs
 * (66,26) (86,26) (106,26), output (86,66). Synced values via
 * {@link IntSplitContainerData}: [water, geothermal fuel, coolant,
 * superheated steam out, temperature K, stateCode, forgeProgress,
 * forgeDuration, scramCooldownTicks, throttleOrdinal].
 */
public class MagmaCoreMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 4;
    public static final int[][] INPUT_SLOTS = {{66, 26}, {86, 26}, {106, 26}};
    public static final int OUTPUT_SLOT_X = 86;
    public static final int OUTPUT_SLOT_Y = 66;
    public static final int DATA_COUNT = 10;
    public static final int BUTTON_THROTTLE = 0;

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
        MoltaItemInventory inventory = core != null ? core.getInventory() : new MoltaItemInventory(MACHINE_SLOTS);
        for (int i = 0; i < INPUT_SLOTS.length; i++) {
            addSlot(new MoltaSlot(inventory, i, INPUT_SLOTS[i][0], INPUT_SLOTS[i][1]));
        }
        addSlot(new MoltaSlot(inventory, 3, OUTPUT_SLOT_X, OUTPUT_SLOT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 115 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 173));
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

    public MagmaCoreThermalLogic.CoolantThrottle throttle() {
        return MagmaCoreThermalLogic.CoolantThrottle.byOrdinal(data.value(9));
    }

    public void refreshFromCore() {
        if (core == null) {
            return;
        }
        data.setValue(0, core.getWaterAmount());
        data.setValue(1, core.getFuelAmount());
        data.setValue(2, core.getCoolantAmount());
        data.setValue(3, core.getOutputAmount());
        data.setValue(4, core.getMaxTempK());
        data.setValue(5, core.stateCode());
        data.setValue(6, core.getForgeProgress());
        data.setValue(7, Math.max(1, core.getForgeDuration()));
        data.setValue(8, core.getScramCooldownTicks());
        data.setValue(9, core.getThrottle().ordinal());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_THROTTLE && core != null && !player.level().isClientSide()
                && !player.isSpectator() && stillValid(player)) {
            core.cycleThrottle();
            refreshFromCore();
            return true;
        }
        return false;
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
