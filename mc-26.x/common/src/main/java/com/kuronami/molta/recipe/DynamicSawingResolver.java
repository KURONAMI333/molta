package com.kuronami.molta.recipe;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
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
 * <p>All lookups are restricted to the loaded recipe holders and item tags;
 * nothing is serialized as recipe JSON. Server levels read recipes from
 * {@code ServerLevel.recipeAccess()}, while client levels read the cache
 * filled by {@link MoltaClientRecipeCache} from loader sync events.
 * {@link #resolve(Level, ItemStack)} is cached per item and invalidated when
 * the recipe manager or recipe collection instance changes.</p>
 */
public final class DynamicSawingResolver {
    private static RecipeManager cachedManager;
    private static Collection<RecipeHolder<?>> cachedRecipeSource;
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
        RecipeManager manager = level instanceof ServerLevel serverLevel ? serverLevel.recipeAccess() : null;
        Collection<RecipeHolder<?>> recipes = manager != null
                ? manager.getRecipes()
                : MoltaClientRecipeCache.all();
        synchronized (DynamicSawingResolver.class) {
            Item item = input.getItem();
            ensureCache(manager, recipes);
            if (resolveCache.containsKey(item)) {
                return resolveCache.get(item);
            }
            Optional<SawingRecipe> resolved = Optional.empty();
            if (DynamicSawingPlan.isDynamicEligible(input.typeHolder().is(ItemTags.LOGS),
                    explicitSawingInputs.contains(item))) {
                ItemStack planks = plankOutputFor(recipes, level, item);
                if (!planks.isEmpty()) {
                    resolved = Optional.of(createRecipe(item, planks.getItem()));
                }
            }
            resolveCache.put(item, resolved);
            return resolved;
        }
    }

    /** Drops all dynamic sawing caches. */
    public static synchronized void clearCache() {
        cachedManager = null;
        cachedRecipeSource = null;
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

    /** Dynamic sawing recipes resolved from an arbitrary recipe collection (for example the client cache). */
    public static List<SawingRecipe> collectDynamicRecipes(Collection<RecipeHolder<?>> recipes,
            @Nullable Level level) {
        return collectDynamicRecipeHolders(recipes, level).stream()
                .map(RecipeHolder::value)
                .toList();
    }

    /**
     * Builds synthetic recipe holders for every uncovered log with a
     * 1-log-to-4-planks crafting recipe. Ids are {@code molta:sawing/dynamic_<ns>_<path>}.
     *
     * <p>The registry provider is no longer required in 26.x and is accepted
     * only for source compatibility.</p>
     */
    public static List<RecipeHolder<SawingRecipe>> collectDynamicRecipeHolders(RecipeManager manager,
            HolderLookup.Provider registries, @Nullable Level level) {
        if (manager == null || registries == null) {
            return new ArrayList<>();
        }
        return collectDynamicRecipeHolders(manager.getRecipes(), level);
    }

    /**
     * Builds synthetic recipe holders from the given recipe collection (server
     * recipes or {@link MoltaClientRecipeCache#all()}).
     */
    public static List<RecipeHolder<SawingRecipe>> collectDynamicRecipeHolders(
            Collection<RecipeHolder<?>> recipes, @Nullable Level level) {
        List<RecipeHolder<SawingRecipe>> holders = new ArrayList<>();
        if (recipes == null) {
            return holders;
        }
        Set<Item> explicit = collectExplicitInputs(recipes);
        List<Item> logs = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)) {
            logs.add(holder.value());
        }
        logs.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        for (Item item : logs) {
            if (!DynamicSawingPlan.isDynamicEligible(true, explicit.contains(item))) {
                continue;
            }
            ItemStack planks = plankOutputFor(recipes, level, item);
            if (planks.isEmpty()) {
                continue;
            }
            Identifier inputId = BuiltInRegistries.ITEM.getKey(item);
            ResourceKey<Recipe<?>> id = ResourceKey.create(Registries.RECIPE,
                    Identifier.fromNamespaceAndPath(Molta.MODID,
                            DynamicSawingPlan.recipePath(inputId.toString())));
            holders.add(new RecipeHolder<>(id, createRecipe(item, planks.getItem())));
        }
        return holders;
    }

    private static void ensureCache(@Nullable RecipeManager manager, Collection<RecipeHolder<?>> recipes) {
        if (manager != cachedManager || recipes != cachedRecipeSource) {
            cachedManager = manager;
            cachedRecipeSource = recipes;
            resolveCache = new HashMap<>();
            explicitSawingInputs = collectExplicitInputs(recipes);
        }
    }

    private static Set<Item> collectExplicitInputs(Collection<RecipeHolder<?>> recipes) {
        Set<Item> inputs = new HashSet<>();
        for (RecipeHolder<?> holder : recipes) {
            if (!(holder.value() instanceof SawingRecipe sawing)) {
                continue;
            }
            Ingredient ingredient = sawing.getInput();
            if (ingredient == null || ingredient.isEmpty()) {
                continue;
            }
            ingredient.items().forEach(itemHolder -> {
                Item item = itemHolder.value();
                if (item != null) {
                    inputs.add(item);
                }
            });
        }
        return inputs;
    }

    private static ItemStack plankOutputFor(Collection<RecipeHolder<?>> recipes, @Nullable Level level, Item item) {
        ItemStack single = new ItemStack(item);
        CraftingInput craftingInput = CraftingInput.of(1, 1, List.of(single));
        for (RecipeHolder<?> holder : recipes) {
            if (!(holder.value() instanceof CraftingRecipe recipe)) {
                continue;
            }
            boolean matched;
            if (level != null) {
                matched = recipe.matches(craftingInput, level);
            } else {
                // Without a level (e.g. offline display), match the 1x1 ingredients directly.
                List<Ingredient> ingredients = recipe.placementInfo().ingredients();
                matched = ingredients.size() == 1 && ingredients.get(0).test(single);
            }
            if (!matched) {
                continue;
            }
            ItemStack result = recipe.assemble(craftingInput);
            if (DynamicSawingPlan.isPlankLogCraft(result.getCount(), result.typeHolder().is(ItemTags.PLANKS))) {
                return result;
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
