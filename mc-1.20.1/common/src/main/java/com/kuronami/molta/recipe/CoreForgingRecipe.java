package com.kuronami.molta.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Magma Core forging recipe: one to three item ingredients (matched in any
 * slot order), a minimum core temperature, superheated steam per tick, a
 * duration and one item output. Catalyst injectors shorten the duration.
 */
public class CoreForgingRecipe implements Recipe<CoreForgingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "core_forging/unbound");
    private final List<Ingredient> ingredients;
    private final int minTempK;
    private final int steamPerTick;
    private final int durationTicks;
    private final ItemStack result;

    public CoreForgingRecipe(List<Ingredient> ingredients, int minTempK, int steamPerTick,
            int durationTicks, ItemStack result) {
        this.ingredients = ingredients == null ? List.of() : List.copyOf(ingredients);
        this.minTempK = Math.max(1, minTempK);
        this.steamPerTick = Math.max(1, steamPerTick);
        this.durationTicks = Math.max(1, durationTicks);
        this.result = result == null ? ItemStack.EMPTY : result;
    }

    public CoreForgingRecipe(ResourceLocation id, List<Ingredient> ingredients, int minTempK, int steamPerTick,
            int durationTicks, ItemStack result) {
        this(ingredients, minTempK, steamPerTick, durationTicks, result);
        if (id != null) {
            this.id = id;
        }
    }

    /**
     * Slot indices consumed by this recipe for {@code input}, in ingredient
     * order, or {@code null} when the input does not match. Each slot is used
     * at most once, so order does not matter.
     */
    @Nullable
    public int[] matchSlots(CoreForgingRecipeInput input) {
        int[] slots = new int[ingredients.size()];
        boolean[] used = new boolean[input.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            boolean matched = false;
            for (int slot = 0; slot < input.size(); slot++) {
                if (used[slot]) {
                    continue;
                }
                ItemStack stack = input.getItem(slot);
                if (!stack.isEmpty() && ingredient.test(stack)) {
                    used[slot] = true;
                    slots[i] = slot;
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return null;
            }
        }
        return slots;
    }

    @Override
    public boolean matches(CoreForgingRecipeInput input, Level level) {
        return matchSlots(input) != null;
    }

    @Override
    public ItemStack assemble(CoreForgingRecipeInput input, RegistryAccess registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.addAll(ingredients);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CORE_FORGING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.CORE_FORGING.get();
    }

    public int minTempK() {
        return minTempK;
    }

    public int steamPerTick() {
        return steamPerTick;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public ItemStack result() {
        return result;
    }

    public static class Serializer implements RecipeSerializer<CoreForgingRecipe> {

        @Override
        public CoreForgingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            List<Ingredient> ingredients = new ArrayList<>();
            JsonElement rawIngredients = json.get("ingredients");
            if (rawIngredients != null && rawIngredients.isJsonArray()) {
                JsonArray array = rawIngredients.getAsJsonArray();
                for (JsonElement element : array) {
                    Ingredient ingredient = MoltaRecipeJsonHelper.parseIngredient(element);
                    if (ingredient != null && !ingredient.isEmpty()) {
                        ingredients.add(ingredient);
                    }
                }
            }
            int minTempK = MoltaRecipeJsonHelper.getInt(json, "min_temp_k", 0);
            int steamPerTick = MoltaRecipeJsonHelper.getInt(json, "steam_per_tick", 0);
            int durationTicks = MoltaRecipeJsonHelper.getInt(json, "duration_ticks", 0);
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            return new CoreForgingRecipe(recipeId, ingredients, minTempK, steamPerTick, durationTicks, result);
        }

        @Override
        public @Nullable CoreForgingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            int count = Math.max(0, buf.readVarInt());
            List<Ingredient> ingredients = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ingredients.add(MoltaRecipeJsonHelper.readIngredient(buf));
            }
            int minTempK = buf.readVarInt();
            int steamPerTick = buf.readVarInt();
            int durationTicks = buf.readVarInt();
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            return new CoreForgingRecipe(recipeId, ingredients, minTempK, steamPerTick, durationTicks, result);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CoreForgingRecipe recipe) {
            buf.writeVarInt(recipe.ingredients.size());
            for (Ingredient ingredient : recipe.ingredients) {
                MoltaRecipeJsonHelper.writeIngredient(buf, ingredient);
            }
            buf.writeVarInt(recipe.minTempK);
            buf.writeVarInt(recipe.steamPerTick);
            buf.writeVarInt(recipe.durationTicks);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
        }
    }
}
