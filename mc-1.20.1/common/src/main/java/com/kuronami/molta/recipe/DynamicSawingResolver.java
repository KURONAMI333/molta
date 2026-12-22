package com.kuronami.molta.recipe;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dynamic sawing fallback for logs added by other mods (logs, stripped logs,
 * wood blocks). Any item in {@code #minecraft:logs} that is not covered by an
 * explicit {@code molta:sawing} recipe and crafts into 4 planks
 * ({@code #minecraft:planks}) can be sawn into 6 planks plus 1 sawdust.
 *
 * <p>All lookups are restricted to the recipe manager and the loaded item
 * tags; nothing is serialized as recipe JSON. {@link #resolve(Level, ItemStack)}
 * is cached per item and invalidated when the recipe manager or its recipe
 * collection changes (the client replaces recipes in place on sync).
 */
public final class DynamicSawingResolver {
    private static RecipeManager cachedManager;
    private static List<Recipe<?>> cachedRecipeSnapshot = List.of();
    private static Map<Item, Optional<SawingRecipe>> resolveCache = new HashMap<>();
    private static Set<Item> explicitSawingInputs = new HashSet<>();

    private DynamicSawingResolver() {
    }

    /**
     * Resolves the dynamic sawing recipe for a single item stack, if it is an
     * uncovered log that has a 1-log-to-4-planks crafting recipe.
     */
    public static Optional<SawingRecipe> resolve(Level level, ItemStack input) {
        if (level == null || input == null || input.isEmpty()) {
            return Optional.empty();
        }
        Item item = input.getItem();
        RecipeManager manager = level.getRecipeManager();
        ensureCache(manager);
        if (resolveCache.containsKey(item)) {
            return resolveCache.get(item);
        }
        Optional<SawingRecipe> resolved = Optional.empty();
        if (DynamicSawingPlan.isDynamicEligible(input.is(ItemTags.LOGS),
                explicitSawingInputs.contains(item))) {
            ItemStack planks = plankOutputFor(manager, level.registryAccess(), level, item);
            if (!planks.isEmpty()) {
                ResourceLocation inputId = BuiltInRegistries.ITEM.getKey(item);
                ResourceLocation id = new ResourceLocation(
                        Molta.MODID, DynamicSawingPlan.recipePath(inputId.toString()));
                resolved = Optional.of(createRecipe(id, item, planks.getItem()));
            }
        }
        resolveCache.put(item, resolved);
        return resolved;
    }

    /** Drops all dynamic sawing caches. */
    public static void clearCache() {
        cachedManager = null;
        cachedRecipeSnapshot = List.of();
        resolveCache = new HashMap<>();
        explicitSawingInputs = new HashSet<>();
    }

    /** Dynamic sawing recipes for display or inspection. */
    public static List<SawingRecipe> collectDynamicRecipes(RecipeManager manager,
            RegistryAccess registries, @Nullable Level level) {
        return collectDynamicRecipeHolders(manager, registries, level);
    }

    /**
     * Builds synthetic sawing recipes for every uncovered log with a
     * 1-log-to-4-planks crafting recipe. Each recipe id is
     * {@code molta:sawing/dynamic_<ns>_<path>}. The name is kept from the
     * 1.21.1 holder-based API so compat integrations can call it unchanged.
     */
    public static List<SawingRecipe> collectDynamicRecipeHolders(RecipeManager manager,
            RegistryAccess registries, @Nullable Level level) {
        List<SawingRecipe> recipes = new ArrayList<>();
        if (manager == null) {
            return recipes;
        }
        Set<Item> explicit = collectExplicitInputs(manager);
        List<Item> logs = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)) {
            logs.add(holder.value());
        }
        logs.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        for (Item item : logs) {
            if (!DynamicSawingPlan.isDynamicEligible(true, explicit.contains(item))) {
                continue;
            }
            ItemStack planks = plankOutputFor(manager, registries, level, item);
            if (planks.isEmpty()) {
                continue;
            }
            ResourceLocation inputId = BuiltInRegistries.ITEM.getKey(item);
            ResourceLocation id = new ResourceLocation(
                    Molta.MODID, DynamicSawingPlan.recipePath(inputId.toString()));
            recipes.add(createRecipe(id, item, planks.getItem()));
        }
        return recipes;
    }

    private static void ensureCache(RecipeManager manager) {
        List<Recipe<?>> snapshot = new ArrayList<>(manager.getRecipes());
        if (manager != cachedManager || !snapshot.equals(cachedRecipeSnapshot)) {
            cachedManager = manager;
            cachedRecipeSnapshot = snapshot;
            resolveCache = new HashMap<>();
            explicitSawingInputs = collectExplicitInputs(manager);
        }
    }

    private static Set<Item> collectExplicitInputs(RecipeManager manager) {
        Set<Item> inputs = new HashSet<>();
        for (SawingRecipe recipe : manager.getAllRecipesFor(ModRecipeTypes.SAWING.get())) {
            Ingredient ingredient = recipe.getInput();
            if (ingredient == null || ingredient.isEmpty()) {
                continue;
            }
            for (ItemStack stack : ingredient.getItems()) {
                if (!stack.isEmpty()) {
                    inputs.add(stack.getItem());
                }
            }
        }
        return inputs;
    }

    private static ItemStack plankOutputFor(RecipeManager manager, RegistryAccess registries,
            @Nullable Level level, Item item) {
        ItemStack single = new ItemStack(item);
        if (level != null) {
            NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
            items.set(0, single);
            CraftingContainer craftingInput = new TransientCraftingContainer(null, 1, 1, items);
            for (CraftingRecipe recipe : manager.getRecipesFor(RecipeType.CRAFTING, craftingInput, level)) {
                ItemStack result = recipe.getResultItem(registries);
                if (DynamicSawingPlan.isPlankLogCraft(result.getCount(), result.is(ItemTags.PLANKS))) {
                    return result.copy();
                }
            }
            return ItemStack.EMPTY;
        }
        // Without a level (e.g. offline display), match the 1x1 ingredient directly.
        for (CraftingRecipe recipe : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = recipe.getResultItem(registries);
            if (!DynamicSawingPlan.isPlankLogCraft(result.getCount(), result.is(ItemTags.PLANKS))) {
                continue;
            }
            NonNullList<Ingredient> ingredients = recipe.getIngredients();
            if (ingredients.size() == 1 && ingredients.get(0).test(single)) {
                return result.copy();
            }
        }
        return ItemStack.EMPTY;
    }

    private static SawingRecipe createRecipe(ResourceLocation id, Item log, Item planks) {
        return new SawingRecipe(
                id,
                Ingredient.of(log),
                new ItemStack(planks, DynamicSawingPlan.PLANKS_OUTPUT),
                new ItemStack(ModItems.SAWDUST.get(), DynamicSawingPlan.SAWDUST_OUTPUT),
                DynamicSawingPlan.SAWDUST_CHANCE,
                DynamicSawingPlan.TICKS);
    }
}

/** Pure decision logic for dynamic sawing, independent of Minecraft types. */
final class DynamicSawingPlan {
    static final int PLANKS_OUTPUT = 6;
    static final int SAWDUST_OUTPUT = 1;
    static final float SAWDUST_CHANCE = 1.0F;
    static final int TICKS = 40;
    static final int CRAFTED_PLANKS = 4;

    private DynamicSawingPlan() {
    }

    static boolean isDynamicEligible(boolean isLog, boolean hasExplicitSawing) {
        return isLog && !hasExplicitSawing;
    }

    static boolean isPlankLogCraft(int outputCount, boolean outputIsPlanks) {
        return outputCount == CRAFTED_PLANKS && outputIsPlanks;
    }

    static String recipePath(String inputId) {
        String raw = inputId == null ? "" : inputId.trim();
        String namespace = "minecraft";
        String path = raw;
        int colon = raw.indexOf(':');
        if (colon >= 0) {
            if (colon > 0) {
                namespace = raw.substring(0, colon);
            }
            path = raw.substring(colon + 1);
        }
        String safeNamespace = sanitize(namespace);
        String safePath = sanitize(path);
        if (safeNamespace.isEmpty()) {
            safeNamespace = "minecraft";
        }
        if (safePath.isEmpty()) {
            safePath = "unknown";
        }
        return "sawing/dynamic_" + safeNamespace + "_" + safePath;
    }

    private static String sanitize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }
}
