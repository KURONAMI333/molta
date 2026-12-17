package com.kuronami.molta.registry.menu;

import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class SteamCrafterMenu extends AbstractContainerMenu {
    public static final int GHOST_SLOTS = SteamCrafterBlockEntity.GHOST_SLOTS;
    public static final int MACHINE_SLOTS = SteamCrafterBlockEntity.MACHINE_SLOTS;
    public static final int PLAYER_START = GHOST_SLOTS + MACHINE_SLOTS;
    private static final int INPUT_MENU_START = GHOST_SLOTS;
    private static final int INPUT_MENU_END = GHOST_SLOTS + SteamCrafterBlockEntity.INPUT_SLOTS;
    private static final int MODULE_MENU_START = GHOST_SLOTS + 10;
    private static final int MODULE_MENU_END = GHOST_SLOTS + MACHINE_SLOTS;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    private static final int PATTERN_ORIGIN_X = 29;
    private static final int PATTERN_ORIGIN_Y = 18;

    private final SteamCrafterBlockEntity machine;
    private final ItemStackHandler ghostPattern;
    private final IntSplitContainerData data = new IntSplitContainerData(3);

    public SteamCrafterMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveMachine(playerInventory, pos));
    }

    private static SteamCrafterBlockEntity resolveMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamCrafterBlockEntity machine ? machine : null;
    }

    public SteamCrafterMenu(int windowId, Inventory playerInventory, SteamCrafterBlockEntity machine) {
        super(ModMenus.STEAM_CRAFTER.get(), windowId);
        this.machine = machine;
        this.ghostPattern = machine != null
                ? machine.getGhostPattern()
                : new ItemStackHandler(GHOST_SLOTS);
        addGhostSlots();
        if (machine != null) {
            addMachineSlots(machine.getInventory());
        } else {
            addMachineSlots(new ItemStackHandler(MACHINE_SLOTS));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 114 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 172));
        }
        addDataSlots(data);
        refreshFromMachine();
    }

    private void addGhostSlots() {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int index = row * 3 + col;
                addSlot(new SlotItemHandler(ghostPattern, index,
                        PATTERN_ORIGIN_X + col * 18, PATTERN_ORIGIN_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                });
            }
        }
    }

    private void addMachineSlots(ItemStackHandler inventory) {
        for (int i = 0; i < SteamCrafterBlockEntity.INPUT_SLOTS; i++) {
            addSlot(new SlotItemHandler(inventory, i, 8 + i * 18, 80));
        }
        addSlot(new SlotItemHandler(inventory, SteamCrafterBlockEntity.OUTPUT_SLOT, 115, 36) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new SlotItemHandler(inventory, 10 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
        }
    }

    public SteamCrafterBlockEntity machine() {
        return machine;
    }

    public IntSplitContainerData data() {
        return data;
    }

    public void refreshFromMachine() {
        if (machine == null) {
            return;
        }
        data.setValue(0, machine.getSteamAmount());
        data.setValue(1, machine.getProgress());
        data.setValue(2, machine.getEffectiveTicks());
    }

    @Override
    public void broadcastChanges() {
        refreshFromMachine();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < GHOST_SLOTS) {
            if (clickType == ClickType.PICKUP) {
                ItemStack carried = getCarried();
                if (button == 0 && !carried.isEmpty()) {
                    ghostPattern.setStackInSlot(slotId, carried.copyWithCount(1));
                } else if (button == 1 || carried.isEmpty() || button == 0) {
                    ghostPattern.setStackInSlot(slotId, ItemStack.EMPTY);
                }
                if (player instanceof ServerPlayer) {
                    broadcastChanges();
                }
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean stillValid(Player player) {
        BlockEntity be = machine;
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
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem() || index < GHOST_SLOTS) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index >= PLAYER_START) {
            boolean moved;
            if (stack.is(ModItems.MACHINE_UPGRADE_MODULES)) {
                moved = moveItemStackTo(stack, MODULE_MENU_START, MODULE_MENU_END, false);
            } else {
                moved = moveItemStackTo(stack, INPUT_MENU_START, INPUT_MENU_END, false);
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, PLAYER_START, slots.size(), true)) {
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
