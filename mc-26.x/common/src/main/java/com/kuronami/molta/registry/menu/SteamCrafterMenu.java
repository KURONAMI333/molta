package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaInputSlotBase;
import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.blockentity.SteamCrafterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Menu for {@link SteamCrafterBlockEntity}.
 * Slots:
 * <ul>
 *   <li>0: vanilla crafting result slot</li>
 *   <li>1..9: 3x3 crafting grid (physical when unlocked, ghost pattern when locked)</li>
 *   <li>10..18: 9-slot material input buffer</li>
 *   <li>19: output slot</li>
 *   <li>20..22: 3 upgrade module slots</li>
 *   <li>23..58: player inventory and hotbar</li>
 * </ul>
 * Synced {@link IntSplitContainerData} values:
 * {@code [displaySteam, progress, effectiveTicks, patternLocked, displayCapacity, pressureMbar, superheated]}.
 */
public class SteamCrafterMenu extends RecipeBookMenu {
    public static final int RESULT_SLOT = 0;
    public static final int CRAFT_SLOT_START = 1;
    public static final int CRAFT_SLOT_END = 10;
    public static final int GHOST_SLOTS = SteamCrafterBlockEntity.GHOST_SLOTS;
    public static final int MACHINE_SLOTS = SteamCrafterBlockEntity.MACHINE_SLOTS;
    public static final int INPUT_MENU_START = 10;
    public static final int INPUT_MENU_END = 19;
    public static final int OUTPUT_MENU_SLOT = 19;
    public static final int MODULE_MENU_START = 20;
    public static final int MODULE_MENU_END = 23;
    public static final int PLAYER_START = 23;
    public static final int[][] MODULE_SLOTS = {{151, 16}, {151, 35}, {151, 54}};
    public static final int PATTERN_ORIGIN_X = 29;
    public static final int PATTERN_ORIGIN_Y = 18;
    public static final int OUTPUT_X = 115;
    public static final int OUTPUT_Y = 58;
    public static final int BUTTON_TOGGLE_LOCK = 0;

    private final SteamCrafterBlockEntity machine;
    @Nullable
    private final Player ownerPlayer;
    private final IntSplitContainerData data = new IntSplitContainerData(7);
    private final boolean clientSide;
    private final CrafterCraftingContainer craftSlots;
    private final ResultContainer resultSlots = new ResultContainer();
    private boolean placingRecipe;
    private int lastSyncedPatternRevision = -1;
    private boolean ghostQuickCrafting;
    private int ghostQuickCraftType;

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
        Player menuPlayer = playerInventory != null ? playerInventory.player : null;
        this.ownerPlayer = menuPlayer;
        this.clientSide = menuPlayer != null && menuPlayer.level() != null && menuPlayer.level().isClientSide();
        this.craftSlots = new CrafterCraftingContainer();
        if (this.clientSide && machine != null) {
            MoltaItemInventory initialSource = machine.isPatternLocked() ? machine.getGhostPattern() : machine.getCraftingGrid();
            for (int i = 0; i < GHOST_SLOTS; i++) {
                this.craftSlots.setLocalItem(i, initialSource.getStackInSlot(i).copy());
            }
        }
        if (machine != null) {
            data.setValue(3, machine.isPatternLocked() ? 1 : 0);
        }
        addSlot(new ResultSlot(menuPlayer, this.craftSlots, this.resultSlots, RESULT_SLOT, OUTPUT_X, 38) {
            @Override
            public boolean mayPickup(Player player) {
                if (isPatternLocked()) {
                    return false;
                }
                if (!clientSide && machine != null && machine.getPatternRevision() != lastSyncedPatternRevision) {
                    return false;
                }
                return super.mayPickup(player);
            }
        });
        addGridSlots();
        if (machine != null) {
            addMachineSlots(machine.getInventory());
        } else {
            addMachineSlots(new MoltaItemInventory(MACHINE_SLOTS));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInventory, 9 + row * 9 + col, 8 + col * 18, 114 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInventory, col, 8 + col * 18, 172));
        }
        addDataSlots(data);
        refreshFromMachine();
        if (!this.clientSide && machine != null && menuPlayer instanceof ServerPlayer serverPlayer) {
            machine.onMenuOpened(serverPlayer);
        }
        if (!this.clientSide) {
            updateCraftingResult(null, false);
        }
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static RecipeHolder<CraftingRecipe> resolvePreferredRecipeHint(
            @Nullable Player player, @Nullable SteamCrafterBlockEntity machine) {
        if (player == null || machine == null || machine.getPreferredRecipeId() == null) {
            return null;
        }
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        ResourceKey<Recipe<?>> key =
                ResourceKey.create(Registries.RECIPE, machine.getPreferredRecipeId());
        return serverLevel.recipeAccess().byKey(key)
                .filter(holder -> holder.value() instanceof CraftingRecipe)
                .map(holder -> (RecipeHolder<CraftingRecipe>) holder)
                .orElse(null);
    }

    private void addGridSlots() {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int index = row * 3 + col;
                addSlot(new MoltaInputSlotBase(craftSlots, index,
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

    private void addMachineSlots(MoltaItemInventory inventory) {
        for (int i = 0; i < SteamCrafterBlockEntity.INPUT_SLOTS; i++) {
            addSlot(new MoltaSlot(inventory, i, 8 + i * 18, 80));
        }
        addSlot(new MoltaSlot(inventory, SteamCrafterBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int i = 0; i < MODULE_SLOTS.length; i++) {
            addSlot(new MoltaSlot(inventory, 10 + i, MODULE_SLOTS[i][0], MODULE_SLOTS[i][1]));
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

    /**
     * Recomputes the vanilla crafting result for the active 3x3 grid (physical grid when unlocked,
     * ghost pattern when locked) and optionally records the matched recipe as the machine's preferred recipe.
     */
    public void updateCraftingResult(@Nullable RecipeHolder<CraftingRecipe> recipe) {
        updateCraftingResult(recipe, true);
    }

    public void updateCraftingResult(@Nullable RecipeHolder<CraftingRecipe> recipe, boolean recordPreferred) {
        if (clientSide) {
            return;
        }
        Player player = ownerPlayer;
        if (player == null) {
            return;
        }
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RecipeHolder<CraftingRecipe> effectiveHint = recipe != null
                ? recipe
                : resolvePreferredRecipeHint(player, machine);
        resultSlots.setRecipeUsed(null);
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            CraftingGridBridge.updateCraftingResult(
                    this, serverLevel, serverPlayer, craftSlots, resultSlots, effectiveHint);
        } else {
            CraftingInput input = craftSlots.asCraftInput();
            ItemStack result = ItemStack.EMPTY;
            Optional<RecipeHolder<CraftingRecipe>> optional =
                    serverLevel.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, serverLevel, effectiveHint);
            if (optional.isPresent()) {
                RecipeHolder<CraftingRecipe> holder = optional.get();
                resultSlots.setRecipeUsed(holder);
                ItemStack assembled = holder.value().assemble(input);
                if (assembled.isItemEnabled(level.enabledFeatures())) {
                    result = assembled;
                }
            }
            resultSlots.setItem(0, result);
            setRemoteSlot(RESULT_SLOT, result);
        }
        if (machine != null) {
            if (recordPreferred) {
                RecipeHolder<?> used = resultSlots.getRecipeUsed();
                if (used != null) {
                    machine.setPreferredRecipeId(used.id().identifier());
                } else if (craftSlots.isEmpty()) {
                    machine.setPreferredRecipeId(null);
                }
            }
            lastSyncedPatternRevision = machine.getPatternRevision();
        }
    }

    /** Ensures this menu's ResultSlot matches the latest shared grid before handling a click or shift-move. */
    private void ensureResultFresh() {
        if (!clientSide && machine != null && machine.getPatternRevision() != lastSyncedPatternRevision) {
            updateCraftingResult(null, false);
        }
    }

    @Override
    public void slotsChanged(Container inventory) {
        if (!placingRecipe) {
            updateCraftingResult(null, true);
        }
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
            updateCraftingResult(null, false);
            refreshFromMachine();
            broadcastChanges();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    @Override
    public void broadcastChanges() {
        ensureResultFresh();
        refreshFromMachine();
        super.broadcastChanges();
    }

    @Override
    public boolean canDragTo(Slot slot) {
        if (slot.container == this.resultSlots) {
            return false;
        }
        if (isPatternLocked() && slot.container == this.craftSlots) {
            return false;
        }
        return super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.resultSlots && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput containerInput, Player player) {
        ensureResultFresh();
        boolean gridSlot = slotId >= CRAFT_SLOT_START && slotId < CRAFT_SLOT_END;
        if (!isPatternLocked()) {
            super.clicked(slotId, button, containerInput, player);
            return;
        }
        if (containerInput == ContainerInput.QUICK_CRAFT) {
            int header = getQuickcraftHeader(button);
            if (header == 1 && ghostQuickCrafting && gridSlot) {
                ItemStack carried = getCarried();
                if (!carried.isEmpty()) {
                    setGhostDisplaySlot(slotId - CRAFT_SLOT_START, carried.copyWithCount(1));
                }
                return;
            } else if (header == 0) {
                ghostQuickCraftType = getQuickcraftType(button);
                ghostQuickCrafting = isValidQuickcraftType(ghostQuickCraftType, player) && !getCarried().isEmpty();
                super.clicked(slotId, button, containerInput, player);
                return;
            } else if (header == 2 && ghostQuickCrafting) {
                ghostQuickCrafting = false;
                super.clicked(slotId, button, containerInput, player);
                updateCraftingResult(null, true);
                if (!clientSide) {
                    broadcastChanges();
                }
                return;
            } else {
                ghostQuickCrafting = false;
            }
        } else {
            ghostQuickCrafting = false;
        }
        if (gridSlot) {
            if (containerInput == ContainerInput.PICKUP) {
                ItemStack carried = getCarried();
                if (button == 0 && !carried.isEmpty()) {
                    setGhostDisplaySlot(slotId - CRAFT_SLOT_START, carried.copyWithCount(1));
                } else {
                    setGhostDisplaySlot(slotId - CRAFT_SLOT_START, ItemStack.EMPTY);
                }
                updateCraftingResult(null, true);
                if (!clientSide) {
                    broadcastChanges();
                }
            }
            return;
        }
        super.clicked(slotId, button, containerInput, player);
    }

    public void setGhostDisplaySlot(int gridIndex, ItemStack stack) {
        if (gridIndex < 0 || gridIndex >= GHOST_SLOTS) {
            return;
        }
        if (clientSide || machine == null) {
            craftSlots.setLocalItem(gridIndex, stack);
        } else {
            machine.getGhostPattern().setStackInSlot(gridIndex, stack);
        }
    }

    public void beginPlacingRecipe() {
        placingRecipe = true;
    }

    public void finishPlacingRecipe(ServerLevel level, RecipeHolder<CraftingRecipe> recipe) {
        placingRecipe = false;
        craftSlots.setChanged();
        updateCraftingResult(recipe);
    }

    @Override
    public void fillCraftSlotsStackedContents(StackedItemContents itemHelper) {
        craftSlots.fillStackedContents(itemHelper);
    }

    public void clearCraftingContent() {
        craftSlots.clearContent();
        resultSlots.clearContent();
    }

    public boolean recipeMatches(RecipeHolder<CraftingRecipe> recipe) {
        Player player = ownerPlayer;
        Level level = player != null ? player.level() : null;
        return level != null && recipe.value().matches(craftSlots.asCraftInput(), level);
    }

    public int getResultSlotIndex() {
        return RESULT_SLOT;
    }

    public int getGridWidth() {
        return 3;
    }

    public int getGridHeight() {
        return 3;
    }

    public int getSize() {
        return 10;
    }

    @Override
    public RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    public boolean shouldMoveToInventory(int slotIndex) {
        return slotIndex != RESULT_SLOT;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RecipeBookMenu.PostPlaceAction handlePlacement(
            boolean useMaxItems,
            boolean allowDroppingItemsToClear,
            RecipeHolder<?> recipe,
            ServerLevel level,
            Inventory inventory) {
        if (isPatternLocked()) {
            return RecipeBookMenu.PostPlaceAction.NOTHING;
        }
        RecipeHolder<CraftingRecipe> typedRecipe = (RecipeHolder<CraftingRecipe>) recipe;
        beginPlacingRecipe();
        try {
            List<Slot> inputSlots = slots.subList(CRAFT_SLOT_START, CRAFT_SLOT_END);
            return ServerPlaceRecipe.placeRecipe(new ServerPlaceRecipe.CraftingMenuAccess<CraftingRecipe>() {
                @Override
                public void fillCraftSlotsStackedContents(StackedItemContents stackedContents) {
                    SteamCrafterMenu.this.fillCraftSlotsStackedContents(stackedContents);
                }

                @Override
                public void clearCraftingContent() {
                    resultSlots.clearContent();
                    craftSlots.clearContent();
                }

                @Override
                public boolean recipeMatches(RecipeHolder<CraftingRecipe> recipe) {
                    return SteamCrafterMenu.this.recipeMatches(recipe);
                }
            }, 3, 3, inputSlots, inputSlots, inventory, typedRecipe, useMaxItems, allowDroppingItemsToClear);
        } finally {
            finishPlacingRecipe(level, typedRecipe);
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
        ensureResultFresh();
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index == RESULT_SLOT && isPatternLocked()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index == RESULT_SLOT) {
            stack.getItem().onCraftedBy(stack, player);
            if (!moveItemStackTo(stack, PLAYER_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, result);
        } else if (index >= PLAYER_START) {
            boolean moved;
            if (stack.is(ModItems.MACHINE_UPGRADE_MODULES)) {
                moved = moveItemStackTo(stack, MODULE_MENU_START, MODULE_MENU_END, false);
            } else if (!isPatternLocked()) {
                moved = moveItemStackTo(stack, CRAFT_SLOT_START, CRAFT_SLOT_END, false);
                if (!moved) {
                    moved = moveItemStackTo(stack, INPUT_MENU_START, INPUT_MENU_END, false);
                }
            } else {
                moved = moveItemStackTo(stack, INPUT_MENU_START, INPUT_MENU_END, false);
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        } else if (isPatternLocked() && index >= CRAFT_SLOT_START && index < CRAFT_SLOT_END) {
            return ItemStack.EMPTY;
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
        if (index == RESULT_SLOT) {
            com.kuronami.molta.compat.MoltaCompat.dropItem(player, stack);
        }
        return result;
    }

    /**
     * 3x3 crafting container backed by the machine's physical grid or ghost pattern on the server,
     * and by a plain item list on the client (which receives slot contents from the server).
     */
    private final class CrafterCraftingContainer implements CraftingContainer {
        private final NonNullList<ItemStack> clientItems = NonNullList.withSize(GHOST_SLOTS, ItemStack.EMPTY);
        private final MoltaItemInventory fallbackItems = new MoltaItemInventory(GHOST_SLOTS);

        private MoltaItemInventory serverHandler() {
            if (machine != null) {
                return isPatternLocked() ? machine.getGhostPattern() : machine.getCraftingGrid();
            }
            return fallbackItems;
        }

        private void setLocalItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= GHOST_SLOTS) {
                return;
            }
            if (clientSide) {
                clientItems.set(slot, stack);
            } else {
                fallbackItems.setStackInSlot(slot, stack);
            }
        }

        @Override
        public int getContainerSize() {
            return GHOST_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < GHOST_SLOTS; i++) {
                if (!getItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            if (slot < 0 || slot >= GHOST_SLOTS) {
                return ItemStack.EMPTY;
            }
            if (clientSide) {
                return clientItems.get(slot);
            }
            return serverHandler().getStackInSlot(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (slot < 0 || slot >= GHOST_SLOTS) {
                return ItemStack.EMPTY;
            }
            ItemStack removed;
            if (clientSide) {
                removed = ContainerHelper.removeItem(clientItems, slot, amount);
            } else {
                removed = serverHandler().extractItem(slot, amount, false);
            }
            if (!removed.isEmpty()) {
                SteamCrafterMenu.this.slotsChanged(this);
            }
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot < 0 || slot >= GHOST_SLOTS) {
                return ItemStack.EMPTY;
            }
            if (clientSide) {
                return ContainerHelper.takeItem(clientItems, slot);
            }
            MoltaItemInventory handler = serverHandler();
            ItemStack existing = handler.getStackInSlot(slot);
            if (!existing.isEmpty()) {
                handler.setStackInSlot(slot, ItemStack.EMPTY);
            }
            return existing;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= GHOST_SLOTS) {
                return;
            }
            if (clientSide) {
                clientItems.set(slot, stack);
            } else {
                serverHandler().setStackInSlot(slot, stack);
            }
            SteamCrafterMenu.this.slotsChanged(this);
        }

        @Override
        public void setChanged() {
            if (!clientSide && machine != null) {
                machine.setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            if (clientSide) {
                for (int i = 0; i < GHOST_SLOTS; i++) {
                    if (!clientItems.get(i).isEmpty()) {
                        clientItems.set(i, ItemStack.EMPTY);
                    }
                }
            } else {
                MoltaItemInventory handler = serverHandler();
                for (int i = 0; i < GHOST_SLOTS; i++) {
                    if (!handler.getStackInSlot(i).isEmpty()) {
                        handler.setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
            SteamCrafterMenu.this.slotsChanged(this);
        }

        @Override
        public int getWidth() {
            return 3;
        }

        @Override
        public int getHeight() {
            return 3;
        }

        @Override
        public List<ItemStack> getItems() {
            List<ItemStack> items = new ArrayList<>(GHOST_SLOTS);
            for (int i = 0; i < GHOST_SLOTS; i++) {
                items.add(getItem(i));
            }
            return List.copyOf(items);
        }

        @Override
        public void fillStackedContents(StackedItemContents contents) {
            for (int i = 0; i < GHOST_SLOTS; i++) {
                contents.accountSimpleStack(getItem(i));
            }
        }
    }
}
