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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * Menu for {@link SteamCrafterBlockEntity}.
 * Slots:
 * <ul>
 *   <li>0..8: 3x3 crafting grid (physical when unlocked, ghost pattern when locked)</li>
 *   <li>9..17: 9-slot material input buffer</li>
 *   <li>18: output slot</li>
 *   <li>19..21: 3 upgrade module slots</li>
 *   <li>22..57: player inventory and hotbar</li>
 * </ul>
 * Synced {@link IntSplitContainerData} values:
 * {@code [displaySteam, progress, effectiveTicks, patternLocked, displayCapacity, pressureMbar, superheated]}.
 */
public class SteamCrafterMenu extends AbstractContainerMenu {
    public static final int GHOST_SLOTS = SteamCrafterBlockEntity.GHOST_SLOTS;
    public static final int MACHINE_SLOTS = SteamCrafterBlockEntity.MACHINE_SLOTS;
    public static final int INPUT_MENU_START = GHOST_SLOTS;
    public static final int INPUT_MENU_END = GHOST_SLOTS + SteamCrafterBlockEntity.INPUT_SLOTS;
    public static final int OUTPUT_MENU_SLOT = INPUT_MENU_END;
    public static final int MODULE_MENU_START = GHOST_SLOTS + 10;
    public static final int MODULE_MENU_END = GHOST_SLOTS + MACHINE_SLOTS;
    public static final int PLAYER_START = GHOST_SLOTS + MACHINE_SLOTS;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int PATTERN_ORIGIN_X = 29;
    public static final int PATTERN_ORIGIN_Y = 18;
    public static final int OUTPUT_X = 115;
    public static final int OUTPUT_Y = 36;
    public static final int BUTTON_TOGGLE_LOCK = 0;

    private final SteamCrafterBlockEntity machine;
    private final ItemStackHandler craftingGrid;
    private final ItemStackHandler ghostPattern;
    private final ItemStackHandler clientMirrorGrid;
    private final ActiveGridHandler activeGridHandler;
    private final IntSplitContainerData data = new IntSplitContainerData(7);
    private final boolean clientSide;
    private boolean ghostQuickCrafting;
    private int ghostQuickCraftType;
    private final ItemStack[] cachedPreviewGrid = new ItemStack[GHOST_SLOTS];
    private ItemStack cachedPreviewStack = ItemStack.EMPTY;
    @Nullable
    private Level cachedPreviewLevel;
    private boolean cachedPreviewLocked;
    private boolean previewCacheValid;
    private int previewRecomputeCount;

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
        this.clientSide = playerInventory != null && playerInventory.player != null
                && playerInventory.player.level().isClientSide();
        this.craftingGrid = machine != null
                ? machine.getCraftingGrid()
                : new ItemStackHandler(GHOST_SLOTS);
        this.ghostPattern = machine != null
                ? machine.getGhostPattern()
                : new ItemStackHandler(GHOST_SLOTS);
        this.clientMirrorGrid = new ItemStackHandler(GHOST_SLOTS);
        if (this.clientSide && machine != null) {
            ItemStackHandler initialSource = machine.isPatternLocked() ? this.ghostPattern : this.craftingGrid;
            for (int i = 0; i < GHOST_SLOTS; i++) {
                this.clientMirrorGrid.setStackInSlot(i, initialSource.getStackInSlot(i).copy());
            }
        }
        this.activeGridHandler = new ActiveGridHandler();
        if (machine != null) {
            data.setValue(3, machine.isPatternLocked() ? 1 : 0);
        }
        addGridSlots();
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
        Arrays.fill(this.cachedPreviewGrid, ItemStack.EMPTY);
        addDataSlots(data);
        refreshFromMachine();
        if (!this.clientSide && machine != null && playerInventory != null
                && playerInventory.player instanceof ServerPlayer serverPlayer) {
            machine.onMenuOpened(serverPlayer);
        }
    }

    private void addGridSlots() {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int index = row * 3 + col;
                addSlot(new SlotItemHandler(activeGridHandler, index,
                        PATTERN_ORIGIN_X + col * 18, PATTERN_ORIGIN_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return !isPatternLocked() && SteamCrafterBlockEntity.isValidContainerContent(stack);
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return !isPatternLocked();
                    }

                    @Override
                    public int getMaxStackSize() {
                        return isPatternLocked() ? 1 : super.getMaxStackSize();
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return isPatternLocked() ? 1 : super.getMaxStackSize(stack);
                    }
                });
            }
        }
    }

    private void addMachineSlots(ItemStackHandler inventory) {
        for (int i = 0; i < SteamCrafterBlockEntity.INPUT_SLOTS; i++) {
            addSlot(new SlotItemHandler(inventory, i, 8 + i * 18, 80));
        }
        addSlot(new SlotItemHandler(inventory, SteamCrafterBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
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

    public boolean isPatternLocked() {
        if (!clientSide && machine != null) {
            return machine.isPatternLocked();
        }
        if (data.value(3) != 0) {
            return true;
        }
        return machine != null && machine.isPatternLocked();
    }

    /** Computes the cached output preview stack for the current 3x3 pattern/grid, recomputing only on changes. */
    public ItemStack getPreviewStack(Level level) {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        boolean locked = isPatternLocked();
        boolean match = previewCacheValid && cachedPreviewLevel == level && cachedPreviewLocked == locked;
        if (match) {
            for (int i = 0; i < GHOST_SLOTS; i++) {
                if (!ItemStack.matches(cachedPreviewGrid[i], activeGridHandler.getStackInSlot(i))) {
                    match = false;
                    break;
                }
            }
        }
        if (!match) {
            for (int i = 0; i < GHOST_SLOTS; i++) {
                cachedPreviewGrid[i] = activeGridHandler.getStackInSlot(i).copy();
            }
            cachedPreviewLevel = level;
            cachedPreviewLocked = locked;
            cachedPreviewStack = SteamCrafterBlockEntity.computePreviewResult(level, activeGridHandler);
            previewCacheValid = true;
            previewRecomputeCount++;
        }
        return cachedPreviewStack.copy();
    }

    public int getPreviewRecomputeCount() {
        return previewRecomputeCount;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!clientSide && machine != null && player instanceof ServerPlayer serverPlayer) {
            machine.onMenuClosed(serverPlayer);
        }
    }

    public void refreshFromMachine() {
        if (machine == null) {
            return;
        }
        data.setValue(0, machine.getDisplaySteamAmount());
        data.setValue(1, machine.getProgress());
        data.setValue(2, machine.getEffectiveTicks());
        data.setValue(3, machine.isPatternLocked() ? 1 : 0);
        data.setValue(4, machine.getDisplaySteamCapacity());
        data.setValue(5, machine.getDisplayPressureMbar());
        data.setValue(6, machine.isSuperheatedSteam() ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_LOCK && machine != null) {
            machine.togglePatternLock(player);
            refreshFromMachine();
            broadcastChanges();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public void broadcastChanges() {
        refreshFromMachine();
        super.broadcastChanges();
    }

    @Override
    public boolean canDragTo(Slot slot) {
        if (isPatternLocked() && slot.index >= 0 && slot.index < GHOST_SLOTS) {
            return false;
        }
        return super.canDragTo(slot);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (isPatternLocked()) {
            if (clickType == ClickType.QUICK_CRAFT) {
                int header = getQuickcraftHeader(button);
                if (header == 0) {
                    ghostQuickCraftType = getQuickcraftType(button);
                    ghostQuickCrafting = isValidQuickcraftType(ghostQuickCraftType, player) && !getCarried().isEmpty();
                    super.clicked(slotId, button, clickType, player);
                    return;
                } else if (header == 1 && ghostQuickCrafting && slotId >= 0 && slotId < GHOST_SLOTS) {
                    ItemStack carried = getCarried();
                    if (!carried.isEmpty()) {
                        setGhostDisplaySlot(slotId, carried.copyWithCount(1));
                    }
                    return;
                } else if (header == 2 && ghostQuickCrafting) {
                    ghostQuickCrafting = false;
                    super.clicked(slotId, button, clickType, player);
                    if (player instanceof ServerPlayer) {
                        broadcastChanges();
                    }
                    return;
                } else {
                    ghostQuickCrafting = false;
                }
            } else {
                ghostQuickCrafting = false;
            }
            if (slotId >= 0 && slotId < GHOST_SLOTS) {
                if (clickType == ClickType.PICKUP) {
                    ItemStack carried = getCarried();
                    if (button == 0 && !carried.isEmpty()) {
                        setGhostDisplaySlot(slotId, carried.copyWithCount(1));
                    } else {
                        setGhostDisplaySlot(slotId, ItemStack.EMPTY);
                    }
                    if (player instanceof ServerPlayer) {
                        broadcastChanges();
                    }
                }
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }

    private void setGhostDisplaySlot(int slotId, ItemStack stack) {
        if (clientSide) {
            clientMirrorGrid.setStackInSlot(slotId, stack);
        } else {
            ghostPattern.setStackInSlot(slotId, stack);
        }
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
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (isPatternLocked() && index < GHOST_SLOTS) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index >= PLAYER_START) {
            boolean moved;
            if (stack.is(ModItems.MACHINE_UPGRADE_MODULES)) {
                moved = moveItemStackTo(stack, MODULE_MENU_START, MODULE_MENU_END, false);
            } else if (!isPatternLocked()) {
                moved = moveItemStackTo(stack, 0, GHOST_SLOTS, false);
                if (!moved) {
                    moved = moveItemStackTo(stack, INPUT_MENU_START, INPUT_MENU_END, false);
                }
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

    /** Routes 3x3 slot reads/writes to the client mirror on client, or ghost/grid on server. */
    private final class ActiveGridHandler implements IItemHandlerModifiable {
        private ItemStackHandler target() {
            if (clientSide) {
                return clientMirrorGrid;
            }
            return isPatternLocked() ? ghostPattern : craftingGrid;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            target().setStackInSlot(slot, stack);
        }

        @Override
        public int getSlots() {
            return GHOST_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return target().getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (isPatternLocked()) {
                return stack;
            }
            return target().insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (isPatternLocked()) {
                return ItemStack.EMPTY;
            }
            return target().extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return isPatternLocked() ? 1 : target().getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !isPatternLocked() && target().isItemValid(slot, stack);
        }
    }
}
