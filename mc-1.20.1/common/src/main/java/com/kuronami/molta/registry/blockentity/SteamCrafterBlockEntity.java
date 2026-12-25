package com.kuronami.molta.registry.blockentity;

import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import com.kuronami.molta.machine.MachineAnimation;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.bridge.MoltaItemData;
import com.kuronami.molta.registry.block.SteamCrafterBlock;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaItemSnapshots;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Steam crafting machine with two modes controlled by {@link #isPatternLocked()}:
 * <ul>
 *   <li>Unlocked (default): the 3x3 grid holds physical stacks like a crafting table,
 *       showing an immediate output preview and crafting when steam is supplied.</li>
 *   <li>Locked (automation): the 3x3 grid stores a ghost pattern and pulls ingredients
 *       from the nine-slot input buffer (or piped items) continuously.</li>
 * </ul>
 * Unsafe special/custom recipes ({@link #isUnsafeCustomRecipe(Recipe)}) are always blocked.
 */
public class SteamCrafterBlockEntity extends AbstractSteamProcessingBlockEntity implements GeoBlockEntity, Clearable {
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
    private boolean cachedPatternLocked;
    private List<CraftingRecipe> cachedCandidateRecipes = List.of();

    private boolean patternLocked = false;
    private boolean suppressAutoLock = false;
    @Nullable
    private ResourceLocation preferredRecipeId;
    @Nullable
    private ResourceLocation activeRecipeId;
    private final Set<ServerPlayer> openMenuPlayers = Collections.newSetFromMap(new IdentityHashMap<>());

    private int clientSyncedPressureMbar = -1;
    private boolean clientSyncedSuperheated;
    private boolean hasClientTelemetry;

    /** Real 3x3 crafting grid used when {@link #patternLocked} is false. */
    private final MoltaItemInventory craftingGrid = new MoltaItemInventory(GHOST_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isValidContainerContent(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            patternRevision++;
            setChanged();
            if (!patternLocked) {
                syncBlockUpdate();
            }
        }
    };

    /** Nine-slot ghost pattern container used when {@link #patternLocked} is true. */
    private final MoltaItemInventory ghostPattern = new MoltaItemInventory(GHOST_SLOTS) {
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
            if (!suppressAutoLock && !patternLocked && hasAnyItem(this)) {
                patternLocked = true;
            }
            patternRevision++;
            setChanged();
            syncBlockUpdate();
        }
    };

    private final MoltaItemHandler externalItemHandler;

    private int progress;
    private int effectiveTicks = BASE_TICKS;

    public SteamCrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_CRAFTER.get(), pos, state, MACHINE_SLOTS);
        this.externalItemHandler = new PatternRestrictedItemHandler(super.externalItemHandler());
    }

    /** Real 3x3 crafting grid (used when unlocked). */
    public MoltaItemInventory getCraftingGrid() {
        return craftingGrid;
    }

    /** The nine-slot ghost pattern container; each slot holds at most one sample item. */
    public MoltaItemInventory getGhostPattern() {
        return ghostPattern;
    }

    /** True when locked in automated ghost-pattern mode; false in intuitive direct-grid mode. */
    public boolean isPatternLocked() {
        return patternLocked;
    }

    /** Recipe explicitly selected for the current pattern, or {@code null} when none is selected. */
    @Nullable
    public ResourceLocation getPreferredRecipeId() {
        return preferredRecipeId;
    }

    public void setPreferredRecipeId(@Nullable ResourceLocation recipeId) {
        if (Objects.equals(this.preferredRecipeId, recipeId)) {
            return;
        }
        this.preferredRecipeId = recipeId;
        this.patternRevision++;
        setChanged();
    }

    public int getPatternRevision() {
        return patternRevision;
    }

    /** Active 3x3 slot stack for world-deck rendering (ghost pattern when locked, crafting grid otherwise). */
    public ItemStack getDisplayPatternSlot(int index) {
        if (index < 0 || index >= GHOST_SLOTS) {
            return ItemStack.EMPTY;
        }
        return patternLocked ? ghostPattern.getStackInSlot(index) : craftingGrid.getStackInSlot(index);
    }

    public void togglePatternLock(@Nullable Player player) {
        setPatternLocked(!patternLocked, player);
    }

    public void setPatternLocked(boolean locked) {
        setPatternLocked(locked, null);
    }

    public void setPatternLocked(boolean locked, @Nullable Player player) {
        if (this.patternLocked == locked) {
            return;
        }
        suppressAutoLock = true;
        try {
            if (locked) {
                if (hasAnyItem(craftingGrid)) {
                    for (int i = 0; i < GHOST_SLOTS; i++) {
                        ItemStack gridStack = craftingGrid.getStackInSlot(i);
                        ghostPattern.setStackInSlot(i, gridStack.isEmpty() ? ItemStack.EMPTY : gridStack.copyWithCount(1));
                    }
                } else {
                    clearHandler(ghostPattern);
                }
                moveCraftingGridToInputBuffer(player);
                this.patternLocked = true;
            } else {
                this.patternLocked = false;
                this.preferredRecipeId = null;
                clearHandler(ghostPattern);
            }
        } finally {
            suppressAutoLock = false;
        }
        this.progress = 0;
        this.activeRecipeId = null;
        this.patternRevision++;
        setChanged();
        syncBlockUpdate();
    }

    private void moveCraftingGridToInputBuffer(@Nullable Player player) {
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack stack = craftingGrid.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remaining = stack.copy();
            for (int inputSlot = 0; inputSlot < INPUT_SLOTS && !remaining.isEmpty(); inputSlot++) {
                remaining = inventory.insertItem(inputSlot, remaining, false);
            }
            if (!remaining.isEmpty()) {
                if (player != null) {
                    player.getInventory().placeItemBackInInventory(remaining);
                } else if (level != null && !level.isClientSide) {
                    ItemEntity drop = new ItemEntity(level,
                            worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5,
                            remaining);
                    drop.setDefaultPickUpDelay();
                    level.addFreshEntity(drop);
                }
            }
            craftingGrid.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    private static void clearHandler(MoltaItemInventory handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            if (!handler.getStackInSlot(i).isEmpty()) {
                handler.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    private static boolean hasAnyItem(MoltaItemInventory handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            if (!handler.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static boolean isValidContainerContent(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return true;
        }
        if (MoltaItemData.getBlockEntityData(stack) != null) {
            return false;
        }
        return stack.getItem().canFitInsideContainerItems();
    }

    /** Guard preventing free/NBT-exploiting crafting of dynamic {@link CustomRecipe} or special recipes. */
    public static boolean isUnsafeCustomRecipe(@Nullable Recipe<?> recipe) {
        return recipe == null || recipe.isSpecial() || recipe instanceof CustomRecipe;
    }

    /** Computes the live output preview for any 3x3 item source without consuming items or requiring steam. */
    public static ItemStack computePreviewResult(@Nullable Level level, @Nullable MoltaItemHandler grid) {
        if (level == null || grid == null || grid.getSlots() < GHOST_SLOTS) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> items = new ArrayList<>(GHOST_SLOTS);
        boolean hasAny = false;
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack stack = grid.getStackInSlot(i);
            if (stack.isEmpty()) {
                items.add(ItemStack.EMPTY);
            } else {
                hasAny = true;
                items.add(stack.copyWithCount(1));
            }
        }
        if (!hasAny) {
            return ItemStack.EMPTY;
        }
        TransientCraftingContainer positioned = craftGrid(3, 3, items);
        if (positioned.isEmpty()) {
            return ItemStack.EMPTY;
        }
        RecipeManager manager = level.getRecipeManager();
        for (CraftingRecipe holder : manager.getRecipesFor(RecipeType.CRAFTING, positioned, level)) {
            CraftingRecipe recipe = holder;
            if (isUnsafeCustomRecipe(recipe)) {
                continue;
            }
            if (!recipe.matches(positioned, level)) {
                continue;
            }
            ItemStack result = recipe.assemble(positioned, level.registryAccess());
            if (!result.isEmpty()) {
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Live output preview for this machine's current 3x3 mode. */
    public ItemStack computePreviewResult() {
        return computePreviewResult(level, patternLocked ? ghostPattern : craftingGrid);
    }

    private void syncBlockUpdate() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Connected steam network pool if one is feeding live steam (excludes non-steam fluid pipes). */
    @Nullable
    private SteamSegment connectedSteamSegment() {
        SteamSegment segment = adjacentPoolSegment();
        if (segment == null) {
            return null;
        }
        MoltaFluidStack template = segment.getFluidTemplate();
        if (!template.isEmpty() && !isSteamTankFluid(template)) {
            return null;
        }
        if (segment.isCompressibleSteam() || (!template.isEmpty() && isSteamTankFluid(template))) {
            return segment;
        }
        return null;
    }

    /** Steam amount shown in the menu/GUI: live network pool amount when piped with steam, else internal tank. */
    public int getDisplaySteamAmount() {
        SteamSegment segment = connectedSteamSegment();
        if (segment != null && segment.amountMb() > 0) {
            return (int) Math.min(segment.amountMb(), Integer.MAX_VALUE);
        }
        return getSteamAmount();
    }

    /** Steam capacity shown in the menu/GUI: network pool rated volume when piped with steam, else internal tank capacity. */
    public int getDisplaySteamCapacity() {
        SteamSegment segment = connectedSteamSegment();
        if (segment != null && segment.amountMb() > 0 && segment.ratedVolumeMb() > 0) {
            return (int) Math.max(1L, Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE));
        }
        if (getSteamAmount() > 0) {
            return getSteamCapacityMb();
        }
        if (segment != null && segment.ratedVolumeMb() > 0) {
            return (int) Math.max(1L, Math.min(segment.ratedVolumeMb(), Integer.MAX_VALUE));
        }
        return getSteamCapacityMb();
    }

    /** Live pressure in millibars for GUI container data synchronization. */
    public int getDisplayPressureMbar() {
        return (int) Math.round(currentPressureBar() * 1000.0);
    }

    /** Updates the client-side pressure & superheated readout from synced {@link SteamCrafterMenu} data. */
    public void setClientSyncedTelemetry(int pressureMbar, boolean superheated) {
        this.clientSyncedPressureMbar = pressureMbar;
        this.clientSyncedSuperheated = superheated;
        this.hasClientTelemetry = true;
    }

    @Override
    public double displayPressureBar() {
        if (level != null && level.isClientSide && hasClientTelemetry && clientSyncedPressureMbar >= 0) {
            return clientSyncedPressureMbar / 1000.0;
        }
        return super.displayPressureBar();
    }

    @Override
    public boolean isClientSuperheatedSteam() {
        if (hasClientTelemetry) {
            return clientSyncedSuperheated;
        }
        return super.isClientSuperheatedSteam();
    }

    @Override
    protected boolean consumeSteam(int amount) {
        if (super.consumeSteam(amount)) {
            return true;
        }
        if (amount > 0 && steamTank.getFluidAmount() >= amount) {
            steamTank.drain(amount, MoltaFluidHandler.FluidAction.EXECUTE);
            setChanged();
            return true;
        }
        return false;
    }

    @Override
    protected boolean isInventoryItemValid(int slot, ItemStack stack) {
        if (slot >= 10) {
            return stack.is(ModItems.MACHINE_UPGRADE_MODULES);
        }
        if (slot >= 0 && slot < INPUT_SLOTS) {
            return isValidContainerContent(stack);
        }
        return false;
    }

    @Override
    public MoltaItemHandler externalItemHandler() {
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

    public void onMenuOpened(ServerPlayer player) {
        if (player != null) {
            openMenuPlayers.add(player);
        }
    }

    public void onMenuClosed(ServerPlayer player) {
        if (player != null) {
            openMenuPlayers.remove(player);
        }
    }

    public boolean hasOpenUnlockedGui() {
        if (patternLocked || openMenuPlayers.isEmpty()) {
            return false;
        }
        openMenuPlayers.removeIf(p -> p.isRemoved()
                || !(p.containerMenu instanceof SteamCrafterMenu menu)
                || menu.machine() != this);
        return !openMenuPlayers.isEmpty();
    }

    @Override
    protected void processTick() {
        if (level == null) {
            setActive(false);
            return;
        }
        if (!patternLocked && hasOpenUnlockedGui()) {
            progress = 0;
            activeRecipeId = null;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        CraftingPlan plan = planCraft();
        if (plan == null) {
            progress = 0;
            activeRecipeId = null;
            effectiveTicks = BASE_TICKS;
            setActive(false);
            return;
        }
        if (activeRecipeId != null && !activeRecipeId.equals(plan.recipeId())) {
            progress = 0;
        }
        activeRecipeId = plan.recipeId();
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
        if (manager != cachedRecipeManager
                || patternRevision != cachedPatternRevision
                || patternLocked != cachedPatternLocked) {
            cachedCandidateRecipes = findCandidateRecipes(manager);
            cachedRecipeManager = manager;
            cachedPatternRevision = patternRevision;
            cachedPatternLocked = patternLocked;
        }
        for (CraftingRecipe holder : cachedCandidateRecipes) {
            CraftingPlan plan = patternLocked
                    ? simulateLockedCraft(holder)
                    : simulateDirectCraft(holder);
            if (plan != null) {
                return plan;
            }
        }
        return null;
    }

    private List<CraftingRecipe> findCandidateRecipes(RecipeManager manager) {
        if (level == null) {
            return List.of();
        }
        MoltaItemInventory source = patternLocked ? ghostPattern : craftingGrid;
        List<ItemStack> pattern = new ArrayList<>(GHOST_SLOTS);
        boolean hasPatternItem = false;
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack sample = source.getStackInSlot(i);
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
        TransientCraftingContainer patternInput = craftGrid(3, 3, pattern);
        List<CraftingRecipe> candidates = manager.getRecipesFor(RecipeType.CRAFTING, patternInput, level);
        if (preferredRecipeId != null && candidates.size() > 1) {
            List<CraftingRecipe> ordered = new ArrayList<>(candidates.size());
            CraftingRecipe preferred = null;
            for (CraftingRecipe holder : candidates) {
                if (holder.getId().equals(preferredRecipeId)) {
                    preferred = holder;
                } else {
                    ordered.add(holder);
                }
            }
            if (preferred != null) {
                ordered.add(0, preferred);
            }
            return List.copyOf(ordered);
        }
        return List.copyOf(candidates);
    }

    @Nullable
    private CraftingPlan simulateDirectCraft(CraftingRecipe holder) {
        if (level == null) {
            return null;
        }
        CraftingRecipe recipe = holder;
        if (isUnsafeCustomRecipe(recipe)) {
            return null;
        }
        ItemStack[] gridAfter = new ItemStack[GHOST_SLOTS];
        List<ItemStack> sampleGrid = new ArrayList<>(GHOST_SLOTS);
        boolean any = false;
        for (int i = 0; i < GHOST_SLOTS; i++) {
            ItemStack current = craftingGrid.getStackInSlot(i);
            gridAfter[i] = current.copy();
            if (current.isEmpty()) {
                sampleGrid.add(ItemStack.EMPTY);
            } else {
                any = true;
                sampleGrid.add(current.copyWithCount(1));
            }
        }
        if (!any) {
            return null;
        }
        int left = 3;
        int top = 3;
        int right = -1;
        int bottom = -1;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                if (!sampleGrid.get(r * 3 + c).isEmpty()) {
                    left = Math.min(left, c);
                    top = Math.min(top, r);
                    right = Math.max(right, c);
                    bottom = Math.max(bottom, r);
                }
            }
        }
        if (right < left || bottom < top) {
            return null;
        }
        int width = right - left + 1;
        int height = bottom - top + 1;
        List<ItemStack> tightSample = new ArrayList<>(width * height);
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                tightSample.add(sampleGrid.get((top + r) * 3 + (left + c)));
            }
        }
        TransientCraftingContainer positioned = craftGrid(width, height, tightSample);
        if (positioned.isEmpty() || !recipe.matches(positioned, level)) {
            return null;
        }
        List<ItemStack> consumedList = new ArrayList<>(width * height);
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                int gridSlot = (top + r) * 3 + (left + c);
                ItemStack stack = gridAfter[gridSlot];
                if (stack.isEmpty()) {
                    consumedList.add(ItemStack.EMPTY);
                } else {
                    consumedList.add(stack.copyWithCount(1));
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        gridAfter[gridSlot] = ItemStack.EMPTY;
                    }
                }
            }
        }
        TransientCraftingContainer actualInput = craftGrid(width, height, consumedList);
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
        ItemStack[] inputAfter = new ItemStack[INPUT_SLOTS];
        for (int i = 0; i < INPUT_SLOTS; i++) {
            inputAfter[i] = inventory.getStackInSlot(i).copy();
        }
        NonNullList<ItemStack> remainders = recipe.getRemainingItems(actualInput);
        for (int idx = 0; idx < remainders.size(); idx++) {
            ItemStack remainder = remainders.get(idx);
            if (remainder.isEmpty()) {
                continue;
            }
            int r = idx / width;
            int c = idx % width;
            int gridSlot = (top + r) * 3 + (left + c);
            ItemStack leftover = insertIntoSingleSlotCopy(gridAfter, gridSlot, remainder.copy());
            if (!leftover.isEmpty()) {
                leftover = insertIntoInputCopies(inputAfter, leftover);
            }
            if (!leftover.isEmpty()) {
                outputAfter = mergeIntoOutput(outputAfter, leftover);
                if (outputAfter == null) {
                    return null;
                }
            }
        }
        return new CraftingPlan(holder.getId(), gridAfter, inputAfter, outputAfter);
    }

    @Nullable
    private CraftingPlan simulateLockedCraft(CraftingRecipe holder) {
        if (level == null) {
            return null;
        }
        CraftingRecipe recipe = holder;
        if (isUnsafeCustomRecipe(recipe)) {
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
        TransientCraftingContainer actualInput = craftGrid(width, height, consumedGrid);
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
        return new CraftingPlan(holder.getId(), null, inputAfter, outputAfter);
    }

    private static TransientCraftingContainer craftGrid(int width, int height, List<ItemStack> items) {
        NonNullList<ItemStack> slots = NonNullList.withSize(width * height, ItemStack.EMPTY);
        for (int i = 0; i < slots.size() && i < items.size(); i++) {
            slots.set(i, items.get(i));
        }
        return new TransientCraftingContainer(null, width, height, slots);
    }

    private ItemStack insertIntoSingleSlotCopy(ItemStack[] gridAfter, int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= gridAfter.length) {
            return stack;
        }
        ItemStack remaining = stack.copy();
        ItemStack existing = gridAfter[slot];
        int limit = Math.min(craftingGrid.getSlotLimit(slot), remaining.getMaxStackSize());
        if (existing.isEmpty()) {
            int moved = Math.min(limit, remaining.getCount());
            gridAfter[slot] = remaining.copyWithCount(moved);
            remaining.shrink(moved);
            return remaining;
        }
        if (ItemStack.isSameItemSameTags(existing, remaining)) {
            int room = limit - existing.getCount();
            if (room > 0) {
                int moved = Math.min(room, remaining.getCount());
                existing.grow(moved);
                remaining.shrink(moved);
            }
        }
        return remaining;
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
        if (!ItemStack.isSameItemSameTags(current, incoming)) {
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
            if (!ItemStack.isSameItemSameTags(existing, remaining)) {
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
        if (plan.gridAfter() != null) {
            for (int i = 0; i < GHOST_SLOTS; i++) {
                if (!ItemStack.matches(craftingGrid.getStackInSlot(i), plan.gridAfter()[i])) {
                    craftingGrid.setStackInSlot(i, plan.gridAfter()[i]);
                }
            }
        }
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (!ItemStack.matches(inventory.getStackInSlot(i), plan.inputAfter()[i])) {
                inventory.setStackInSlot(i, plan.inputAfter()[i]);
            }
        }
        if (!ItemStack.matches(inventory.getStackInSlot(OUTPUT_SLOT), plan.outputAfter())) {
            inventory.setStackInSlot(OUTPUT_SLOT, plan.outputAfter());
        }
    }

    private record CraftingPlan(ResourceLocation recipeId, @Nullable ItemStack[] gridAfter,
                                ItemStack[] inputAfter, ItemStack outputAfter) {
    }

    private boolean matchesGhostPattern(ItemStack stack) {
        if (!patternLocked || stack.isEmpty()) {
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

    /** External item view that only accepts pattern-matched items into input slots while locked. */
    private final class PatternRestrictedItemHandler implements MoltaItemHandler {
        private final MoltaItemHandler delegate;

        private PatternRestrictedItemHandler(MoltaItemHandler delegate) {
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

        @Override
        public Object captureSnapshot() {
            return MoltaItemSnapshots.capture(delegate);
        }

        @Override
        public void restoreSnapshot(Object snapshot) {
            MoltaItemSnapshots.restore(snapshot, delegate);
        }

        @Override
        public void onFinalCommit() {
            MoltaItemSnapshots.commit(delegate);
        }
    }

    @Override
    public void dropMachineContents(Level level, BlockPos pos) {
        super.dropMachineContents(level, pos);
        for (int i = 0; i < craftingGrid.getSlots(); i++) {
            ItemStack stack = craftingGrid.getStackInSlot(i);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        stack.copy());
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
                craftingGrid.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void clearContent() {
        clearHandler(inventory);
        clearHandler(craftingGrid);
    }

    @Override
    public void openMenu(Player player) {
        if (level == null || level.isClientSide) {
            return;
        }
        syncBlockUpdate();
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
            com.kuronami.molta.platform.MoltaPlatform.get().openBlockMenu(serverPlayer, provider, worldPosition);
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", progress);
        tag.putInt("EffectiveTicks", effectiveTicks);
        tag.putBoolean("PatternLocked", patternLocked);
        tag.put("CraftingGrid", craftingGrid.serializeNBT());
        tag.put("GhostPattern", ghostPattern.serializeNBT());
        if (preferredRecipeId != null) {
            tag.putString("PreferredRecipe", preferredRecipeId.toString());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        effectiveTicks = tag.contains("EffectiveTicks") ? tag.getInt("EffectiveTicks") : BASE_TICKS;
        if (tag.contains("CraftingGrid")) {
            craftingGrid.deserializeNBT(tag.getCompound("CraftingGrid"));
        }
        suppressAutoLock = true;
        try {
            if (tag.contains("GhostPattern")) {
                ghostPattern.deserializeNBT(tag.getCompound("GhostPattern"));
            }
        } finally {
            suppressAutoLock = false;
        }
        if (tag.contains("PatternLocked")) {
            patternLocked = tag.getBoolean("PatternLocked");
        } else {
            patternLocked = hasAnyItem(ghostPattern);
        }
        preferredRecipeId = tag.contains("PreferredRecipe")
                ? ResourceLocation.tryParse(tag.getString("PreferredRecipe"))
                : null;
        patternRevision++;
        if (tag.contains("Deployed")) {
            animation.markDeployed();
        }
    }

    public AABB getRenderBoundingBox() {
        BlockPos pos = this.getBlockPos();
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (Vec3i offset : SteamCrafterBlock.FOOTPRINT.worldOffsets(dir)) {
                minX = Math.min(minX, pos.getX() + offset.getX());
                minY = Math.min(minY, pos.getY() + offset.getY());
                minZ = Math.min(minZ, pos.getZ() + offset.getZ());
                maxX = Math.max(maxX, pos.getX() + offset.getX());
                maxY = Math.max(maxY, pos.getY() + offset.getY());
                maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
            }
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1.0);
    }
}
