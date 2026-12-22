package com.kuronami.molta.recipe;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import com.kuronami.molta.registry.ModRecipeTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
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
 * collection instance changes (the client replaces recipes in place on sync).
 */
public final class DynamicSawingResolver {
    private static RecipeManager cachedManager;
    private static Collection<RecipeHolder<?>> cachedRecipeCollection;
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
                resolved = Optional.of(createRecipe(item, planks.getItem()));
            }
        }
        resolveCache.put(item, resolved);
        return resolved;
    }

    /** Drops all dynamic sawing caches. */
    public static void clearCache() {
        cachedManager = null;
        cachedRecipeCollection = null;
        resolveCache = new HashMap<>();
        explicitSawingInputs = new HashSet<>();
    }

    /** Dynamic sawing recipes (without holders), for display or inspection. */
    public static List<SawingRecipe> collectDynamicRecipes(RecipeManager manager,
            HolderLookup.Provider registries, @Nullable Level level) {
        return collectDynamicRecipeHolders(manager, registries, level).stream()
                .map(RecipeHolder::value)
                .toList();
    }

    /**
     * Builds synthetic recipe holders for every uncovered log with a
     * 1-log-to-4-planks crafting recipe. Ids are {@code molta:sawing/dynamic_<ns>_<path>}.
     */
    public static List<RecipeHolder<SawingRecipe>> collectDynamicRecipeHolders(RecipeManager manager,
            HolderLookup.Provider registries, @Nullable Level level) {
        List<RecipeHolder<SawingRecipe>> holders = new ArrayList<>();
        if (manager == null || registries == null) {
            return holders;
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
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    Molta.MODID, DynamicSawingPlan.recipePath(inputId.toString()));
            holders.add(new RecipeHolder<>(id, createRecipe(item, planks.getItem())));
        }
        return holders;
    }

    private static void ensureCache(RecipeManager manager) {
        Collection<RecipeHolder<?>> recipes = manager.getRecipes();
        if (manager != cachedManager || recipes != cachedRecipeCollection) {
            cachedManager = manager;
            cachedRecipeCollection = recipes;
            resolveCache = new HashMap<>();
            explicitSawingInputs = collectExplicitInputs(manager);
        }
    }

    private static Set<Item> collectExplicitInputs(RecipeManager manager) {
        Set<Item> inputs = new HashSet<>();
        for (RecipeHolder<SawingRecipe> holder : manager.getAllRecipesFor(ModRecipeTypes.SAWING.get())) {
            Ingredient ingredient = holder.value().getInput();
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

    private static ItemStack plankOutputFor(RecipeManager manager, HolderLookup.Provider registries,
            @Nullable Level level, Item item) {
        ItemStack single = new ItemStack(item);
        if (level != null) {
            CraftingInput craftingInput = CraftingInput.of(1, 1, List.of(single));
            for (RecipeHolder<CraftingRecipe> holder : manager.getRecipesFor(
                    RecipeType.CRAFTING, craftingInput, level)) {
                ItemStack result = holder.value().getResultItem(registries);
                if (DynamicSawingPlan.isPlankLogCraft(result.getCount(), result.is(ItemTags.PLANKS))) {
                    return result.copy();
                }
            }
            return ItemStack.EMPTY;
        }
        // Without a level (e.g. offline display), match the 1x1 ingredient directly.
        for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = holder.value().getResultItem(registries);
            if (!DynamicSawingPlan.isPlankLogCraft(result.getCount(), result.is(ItemTags.PLANKS))) {
                continue;
            }
            NonNullList<Ingredient> ingredients = holder.value().getIngredients();
            if (ingredients.size() == 1 && ingredients.get(0).test(single)) {
                return result.copy();
            }
        }
        return ItemStack.EMPTY;
    }

    private static SawingRecipe createRecipe(Item log, Item planks) {
        return new SawingRecipe(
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
