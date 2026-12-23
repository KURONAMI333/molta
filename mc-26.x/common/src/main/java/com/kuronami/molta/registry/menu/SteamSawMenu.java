package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.blockentity.SteamSawBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

public class SteamSawMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 7;
    public static final int GHOST_SLOT_INDEX = 6;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int GHOST_SLOT_X = 97;
    public static final int GHOST_SLOT_Y = 54;

    private final SteamSawBlockEntity machine;
    private final MoltaItemInventory ghostTarget;
    private final IntSplitContainerData data = new IntSplitContainerData(3);
    private boolean ghostQuickCrafting;
    private int ghostQuickCraftType;

    public SteamSawMenu(int windowId, Inventory playerInventory, BlockPos pos) {
        this(windowId, playerInventory, resolveMachine(playerInventory, pos));
    }

    private static SteamSawBlockEntity resolveMachine(Inventory playerInventory, BlockPos pos) {
        if (playerInventory == null || pos == null || playerInventory.player == null) {
            return null;
        }
        BlockEntity be;
        try {
            be = playerInventory.player.level().getBlockEntity(pos);
        } catch (RuntimeException ignored) {
            return null;
        }
        return be instanceof SteamSawBlockEntity machine ? machine : null;
    }

    public SteamSawMenu(int windowId, Inventory playerInventory, SteamSawBlockEntity machine) {
        super(ModMenus.STEAM_SAW.get(), windowId);
        this.machine = machine;
        this.ghostTarget = machine != null ? machine.getStonecuttingTarget() : new MoltaItemInventory(1);
        if (machine != null) {
            addSlot(new MoltaSlot(machine.getInventory(), 0, 45, 36));
            addSlot(new MoltaSlot(machine.getInventory(), 1, 97, 36) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new MoltaSlot(machine.getInventory(), 2, 119, 36) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(machine.getInventory(), 3 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        } else {
            MoltaItemInventory dummy = new MoltaItemInventory(6);
            addSlot(new MoltaSlot(dummy, 0, 45, 36));
            addSlot(new MoltaSlot(dummy, 1, 97, 36));
            addSlot(new MoltaSlot(dummy, 2, 119, 36));
            for (int i = 0; i < MODULE_SLOTS.length; i++) {
                addSlot(new MoltaSlot(dummy, 3 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
            }
        }
        addSlot(new MoltaSlot(ghostTarget, 0, GHOST_SLOT_X, GHOST_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            @Override
            public ItemStack remove(int amount) {
                return ItemStack.EMPTY;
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
        refreshFromMachine();
    }

    public SteamSawBlockEntity machine() {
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
    public void clicked(int slotId, int button, ContainerInput containerInput, Player player) {
        if (containerInput == ContainerInput.QUICK_CRAFT) {
            int header = getQuickcraftHeader(button);
            if (header == 0) {
                ghostQuickCraftType = getQuickcraftType(button);
                ghostQuickCrafting = isValidQuickcraftType(ghostQuickCraftType, player) && !getCarried().isEmpty();
                super.clicked(slotId, button, containerInput, player);
                return;
            }
            if (header == 1 && ghostQuickCrafting) {
                if (slotId == GHOST_SLOT_INDEX) {
                    ItemStack carried = getCarried();
                    if (!carried.isEmpty()) {
                        setGhostTarget(carried.copyWithCount(1));
                    }
                }
                return;
            }
            if (header == 2 && ghostQuickCrafting) {
                ghostQuickCrafting = false;
                super.clicked(slotId, button, containerInput, player);
                if (machine != null && machine.getLevel() != null && !machine.getLevel().isClientSide()) {
                    broadcastChanges();
                }
                return;
            }
            ghostQuickCrafting = false;
        } else {
            ghostQuickCrafting = false;
        }
        if (slotId == GHOST_SLOT_INDEX) {
            if (containerInput == ContainerInput.PICKUP) {
                ItemStack carried = getCarried();
                if (button == 0 && !carried.isEmpty()) {
                    setGhostTarget(carried.copyWithCount(1));
                } else {
                    setGhostTarget(ItemStack.EMPTY);
                }
                if (machine != null && machine.getLevel() != null && !machine.getLevel().isClientSide()) {
                    broadcastChanges();
                }
            }
            return;
        }
        super.clicked(slotId, button, containerInput, player);
    }

    private void setGhostTarget(ItemStack stack) {
        ghostTarget.setStackInSlot(0, stack);
        if (machine != null) {
            machine.setChanged();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        if (index == GHOST_SLOT_INDEX) {
            return result;
        }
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
        } else if (!moveItemStackTo(stack, 0, GHOST_SLOT_INDEX, false)) {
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
