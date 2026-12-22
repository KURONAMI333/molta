package com.kuronami.molta.recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Thread-safe client-side cache of recipes synchronized from the server.
 *
 * <p>In 26.x the client level no longer exposes a {@code RecipeManager}, so
 * loader events ({@code RecipesReceivedEvent} on NeoForge,
 * {@code ClientRecipeSynchronizedEvent} on Fabric) push the synchronized
 * recipe holders here. Readers always see an immutable snapshot, and
 * {@link #clear()} drops recipes on disconnect so a previous server's recipes
 * are never reused.</p>
 */
public final class MoltaClientRecipeCache {
    private static volatile List<RecipeHolder<?>> recipes = List.of();

    private MoltaClientRecipeCache() {
    }

    /** Replaces the cached snapshot with the synchronized recipes. */
    public static void update(Collection<RecipeHolder<?>> synced) {
        recipes = synced == null ? List.of() : List.copyOf(synced);
    }

    /** Clears the cache (for example when leaving a server). */
    public static void clear() {
        recipes = List.of();
    }

    /** Returns an immutable snapshot of every cached recipe holder. */
    public static List<RecipeHolder<?>> all() {
        return recipes;
    }

    /** Returns the number of cached recipe holders. */
    public static int size() {
        return recipes.size();
    }

    /** Returns cached recipe holders whose recipe type is {@code type}. */
    @SuppressWarnings("unchecked")
    public static <I extends RecipeInput, T extends Recipe<I>> List<RecipeHolder<T>> getAllOfType(RecipeType<T> type) {
        List<RecipeHolder<T>> result = new ArrayList<>();
        if (type == null) {
            return result;
        }
        for (RecipeHolder<?> holder : recipes) {
            if (type.equals(holder.value().getType())) {
                result.add((RecipeHolder<T>) holder);
            }
        }
        return result;
    }
}
