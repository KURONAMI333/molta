package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Steam crafting machine. The 3x3 ghost pattern selects a crafting recipe;
 * physical materials are drawn from the nine input slots, processed over
 * {@link #BASE_TICKS} ticks while steam is consumed, and the result plus any
 * container remainders is committed only after a full simulation on copies.
 */
public class SteamCrafterBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity {
    public static final int BASE_STEAM_PER_TICK = 12;
    public static final int BASE_TICKS = 40;

    public static final int GHOST_SLOTS = 9;
    public static final int INPUT_SLOTS = 9;
    public static final int OUTPUT_SLOT = 9;
    public static final int MACHINE_SLOTS = 13;

    private static final int[] OUTPUT_SLOTS = {OUTPUT_SLOT};
    private static final int[] MODULE_SLOTS = {10, 11, 12};

    private final MachineAnimation<SteamCrafterBlockEntity> animation =
            new MachineAnimation<>(this, MachineAnimation.machineIdOf(this), this::isActive, this::visualStage);

    private int patternRevision;
    @Nullable
    private RecipeManager cachedRecipeManager;
    private int cachedPatternRevision = -1;
    private List<RecipeHolder<CraftingRecipe>> cachedCandidateRecipes = List.of();

    private final ItemStackHandler ghostPattern = new ItemStackHandler(GHOST_SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            ItemStack normalized = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
            super.setStackInSlot(slot, normalized);
        }

        @Override
        protected void onContentsChanged(int slot) {
            patternRevision++;
            setChanged();
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    };

    private final IItemHandler externalItemHandler;

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public SteamCrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_CRAFTER.get(), pos, state, MACHINE_SLOTS);
        this.externalItemHandler = new PatternRestrictedItemHandler(super.externalItemHandler());
    }

    /** The nine-slot ghost pattern container; each slot holds at most one sample item. */
    public ItemStackHandler getGhostPattern() {
        return ghostPattern;
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 10) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        if (slot >= 0 && slot < INPUT_SLOTS) {
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
                return false;
            }
            return stack.canFitInsideContainerItems();
        }
        return false;
    }

    @Override
    public IItemHandler externalItemHandler() {
        return externalItemHandler;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot >= 0 && slot < INPUT_SLOTS;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    protected int[] outputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int[] moduleSlots() {
        return MODULE_SLOTS;
    }

    @Override
    public int baseSteamPerTick() {
        return BASE_STEAM_PER_TICK;
    }

    @Override
    protected MachineFootprint footprint() {
        return SteamCrafterBlock.FOOTPRINT;
    }

    @Override
    protected Direction machineFacing() {
        return getBlockState().getValue(SteamCrafterBlock.FACING);
    }

    public int getProgress() {
        return progress;
    }

    public int getEffectiveTicks() {
        return effectiveTicks;
    }

    @Override
    protected int progressValue() {
        return progress;
    }

    @Override
    protected int effectiveTicksValue() {
        return effectiveTicks;
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        CraftingPlan plan = planCraft();
        if (plan == null) {
            progress = 0;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        effectiveTicks = effectiveTicksFor(BASE_TICKS);
        if (!consumeSteam(steamPerTickFor(BASE_STEAM_PER_TICK))) {
            setActive(false);
            return;
        }
        progress++;
        setActive(true);
        if (progress >= effectiveTicks) {
            applyPlan(plan);
            progress = 0;
        }
    }

    /**
     * Builds a full crafting plan on copies: inputs, output capacity and
     * container remainders must all fit or the plan is rejected without
     * touching the real inventory.
     */
    @Nullable
    private CraftingPlan planCraft() {
        if (level == null) {
            return null;
        }
        RecipeManager manager = level.getRecipeManager();
        if (manager != cachedRecipeManager || patternRevision != cachedPatternRevision) {
            cachedCandidateRecipes = findCandidateRecipes(manager);
            cachedRecipeManager = manager;
            cachedPatternRevision = patternRevision;
        }
        for (RecipeHolder<CraftingRecipe> holder : cachedCandidateRecipes) {
            CraftingPlan plan = simulateCraft(holder.value());
            if (plan != null) {
                return plan;
            }
        }
        return null;
    }

    private List<RecipeHolder<CraftingRecipe>> findCandidateRecipes(RecipeManager manager) {
        if (level == null) {
            return List.of();
        }
        List<ItemStack> pattern = new ArrayList<>(GHOST_SLOTS);
        boolean hasPatternItem = false;
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack sample = ghostPattern.getStackInSlot(i);
            if (sample.isEmpty()) {
                pattern.add(ItemStack.EMPTY);
            } else {
                hasPatternItem = true;
                pattern.add(sample.copyWithCount(1));
            }
        }
        if (!hasPatternItem) {
            return List.of();
        }
        CraftingInput patternInput = CraftingInput.of(3, 3, pattern);
        return List.copyOf(manager.getRecipesFor(RecipeType.CRAFTING, patternInput, level));
    }

    @Nullable
    private CraftingPlan simulateCraft(CraftingRecipe recipe) {
        if (level == null) {
            return null;
        }
        if (recipe.isSpecial() || recipe instanceof CustomRecipe) {
            return null;
        }
        NonNullList<Ingredient> ingredients = recipe.getIngredients();
        int required = 0;
        for (Ingredient ingredient : ingredients) {
            if (ingredient != null && !ingredient.isEmpty()) {
                required++;
            }
        }
        if (required <= 0) {
            return null;
        }
        boolean shaped = recipe instanceof ShapedRecipe;
        int width = 3;
        int height = 3;
        if (shaped) {
            ShapedRecipe shapedRecipe = (ShapedRecipe) recipe;
            width = shapedRecipe.getWidth();
            height = shapedRecipe.getHeight();
            if (width <= 0 || height <= 0 || width * height > GHOST_SLOTS) {
                return null;
            }
        }
        int gridSize = shaped ? width * height : GHOST_SLOTS;
        ItemStack[] inputAfter = new ItemStack[INPUT_SLOTS];
        for (int i = 0; i < INPUT_SLOTS; i++) {
            inputAfter[i] = inventory.getStackInSlot(i).copy();
        }
        List<ItemStack> consumedGrid = new ArrayList<>(gridSize);
        for (int i = 0; i < gridSize; i++) {
            consumedGrid.add(ItemStack.EMPTY);
        }
        int consumedCount = 0;
        int ingredientIndex = 0;
        for (Ingredient ingredient : ingredients) {
            int gridIndex = ingredientIndex++;
            if (ingredient == null || ingredient.isEmpty()) {
                continue;
            }
            int matchedSlot = -1;
            for (int slot = 0; slot < INPUT_SLOTS; slot++) {
                if (!inputAfter[slot].isEmpty() && ingredient.test(inputAfter[slot])) {
                    matchedSlot = slot;
                    break;
                }
            }
            if (matchedSlot < 0) {
                return null;
            }
            ItemStack consumed = inputAfter[matchedSlot].copyWithCount(1);
            inputAfter[matchedSlot].shrink(1);
            if (inputAfter[matchedSlot].isEmpty()) {
                inputAfter[matchedSlot] = ItemStack.EMPTY;
            }
            if (shaped) {
                if (gridIndex >= gridSize) {
                    return null;
                }
                consumedGrid.set(gridIndex, consumed);
            } else {
                if (consumedCount >= gridSize) {
                    return null;
                }
                consumedGrid.set(consumedCount, consumed);
            }
            consumedCount++;
        }
        if (consumedCount <= 0 || consumedCount != required) {
            return null;
        }
        CraftingInput actualInput = CraftingInput.of(width, height, consumedGrid);
        if (!recipe.matches(actualInput, level)) {
            return null;
        }
        ItemStack result = recipe.assemble(actualInput, level.registryAccess());
        if (result.isEmpty()) {
            return null;
        }
        ItemStack outputAfter = mergeIntoOutput(inventory.getStackInSlot(OUTPUT_SLOT).copy(), result);
        if (outputAfter == null) {
            return null;
        }
        for (ItemStack remainder : recipe.getRemainingItems(actualInput)) {
            if (remainder.isEmpty()) {
                continue;
            }
            ItemStack leftover = insertIntoInputCopies(inputAfter, remainder.copy());
            if (!leftover.isEmpty()) {
                outputAfter = mergeIntoOutput(outputAfter, leftover);
                if (outputAfter == null) {
                    return null;
                }
            }
        }
        return new CraftingPlan(inputAfter, outputAfter);
    }

    @Nullable
    private ItemStack mergeIntoOutput(ItemStack current, ItemStack incoming) {
        if (incoming.isEmpty()) {
            return current;
        }
        int incomingLimit = Math.min(inventory.getSlotLimit(OUTPUT_SLOT), incoming.getMaxStackSize());
        if (incoming.getCount() > incomingLimit) {
            return null;
        }
        if (current.isEmpty()) {
            return incoming.copy();
        }
        if (!ItemStack.isSameItemSameComponents(current, incoming)) {
            return null;
        }
        int limit = Math.min(inventory.getSlotLimit(OUTPUT_SLOT), current.getMaxStackSize());
        if (current.getCount() + incoming.getCount() > limit) {
            return null;
        }
        return current.copyWithCount(current.getCount() + incoming.getCount());
    }

    /** Merges a container remainder into the copied input slots; returns what did not fit. */
    private ItemStack insertIntoInputCopies(ItemStack[] inputAfter, ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < INPUT_SLOTS && !remaining.isEmpty(); slot++) {
            ItemStack existing = inputAfter[slot];
            if (existing.isEmpty()) {
                continue;
            }
            if (!ItemStack.isSameItemSameComponents(existing, remaining)) {
                continue;
            }
            int limit = Math.min(inventory.getSlotLimit(slot), existing.getMaxStackSize());
            int room = limit - existing.getCount();
            if (room <= 0) {
                continue;
            }
            int moved = Math.min(room, remaining.getCount());
            existing.grow(moved);
            remaining.shrink(moved);
        }
        for (int slot = 0; slot < INPUT_SLOTS && !remaining.isEmpty(); slot++) {
            if (!inputAfter[slot].isEmpty()) {
                continue;
            }
            int limit = Math.min(inventory.getSlotLimit(slot), remaining.getMaxStackSize());
            int moved = Math.min(limit, remaining.getCount());
            inputAfter[slot] = remaining.copyWithCount(moved);
            remaining.shrink(moved);
        }
        return remaining;
    }

    private void applyPlan(CraftingPlan plan) {
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (!ItemStack.matches(inventory.getStackInSlot(i), plan.inputAfter()[i])) {
                inventory.setStackInSlot(i, plan.inputAfter()[i]);
            }
        }
        if (!ItemStack.matches(inventory.getStackInSlot(OUTPUT_SLOT), plan.outputAfter())) {
            inventory.setStackInSlot(OUTPUT_SLOT, plan.outputAfter());
        }
    }

    private record CraftingPlan(ItemStack[] inputAfter, ItemStack outputAfter) {
    }

    private boolean matchesGhostPattern(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack ghost = ghostPattern.getStackInSlot(i);
            if (!ghost.isEmpty() && ItemStack.isSameItem(stack, ghost)) {
                return true;
            }
        }
        return false;
    }

    /** External item view that only accepts pattern-matched items into input slots. */
    private final class PatternRestrictedItemHandler implements IItemHandler {
        private final IItemHandler delegate;

        private PatternRestrictedItemHandler(IItemHandler delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return delegate.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (isInputSlot(slot) && !matchesGhostPattern(stack)) {
                return stack;
            }
            return delegate.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return delegate.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return delegate.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isInputSlot(slot) && matchesGhostPattern(stack) && delegate.isItemValid(slot, stack);
        }
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
                return new SteamCrafterMenu(windowId, playerInventory, SteamCrafterBlockEntity.this);
            }
        };
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(worldPosition));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        animation.registerControllers(controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animation.getCache();
    }

    public MachineAnimation<SteamCrafterBlockEntity> animation() {
        return animation;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.put("GhostPattern", ghostPattern.serializeNBT(provider));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("GhostPattern")) {
            ghostPattern.deserializeNBT(provider, tag.getCompound("GhostPattern"));
        }
        patternRevision++;
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }
}
