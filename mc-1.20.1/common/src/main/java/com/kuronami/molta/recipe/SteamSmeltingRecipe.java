package com.kuronami.molta.recipe;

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

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "steam_smelting/unbound");
    private final Ingredient primaryIngredient;
    private final int primaryCount;
    private final Ingredient secondaryIngredient;
    private final int secondaryCount;
    private final ItemStack result;
    private final int ticks;

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this.primaryIngredient = primaryIngredient == null ? Ingredient.EMPTY : primaryIngredient;
        this.primaryCount = Math.max(1, primaryCount);
        this.secondaryIngredient = secondaryIngredient == null ? Ingredient.EMPTY : secondaryIngredient;
        this.secondaryCount = Math.max(0, secondaryCount);
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
    }

    public SteamSmeltingRecipe(ResourceLocation id, Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(SteamSmeltingRecipeInput input, Level level) {
        ItemStack primary = input.primary();
        if (primary.isEmpty() || primary.getCount() < primaryCount || !primaryIngredient.test(primary)) {
            return false;
        }
        if (secondaryCount <= 0) {
            return true;
        }
        ItemStack secondary = input.secondary();
        return !secondary.isEmpty() && secondary.getCount() >= secondaryCount && secondaryIngredient.test(secondary);
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input, RegistryAccess registries) {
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
        list.add(primaryIngredient);
        if (secondaryCount > 0) {
            list.add(secondaryIngredient);
        }
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.STEAM_SMELTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.STEAM_SMELTING.get();
    }

    public Ingredient getPrimaryIngredient() {
        return primaryIngredient;
    }

    public int getPrimaryCount() {
        return primaryCount;
    }

    public Ingredient getSecondaryIngredient() {
        return secondaryIngredient;
    }

    public int getSecondaryCount() {
        return secondaryCount;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<SteamSmeltingRecipe> {

        @Override
        public SteamSmeltingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient primaryIngredient = MoltaRecipeJsonHelper.ingredient(json, "primary_ingredient");
            int primaryCount = MoltaRecipeJsonHelper.getInt(json, "primary_count", 1);
            Ingredient secondaryIngredient = MoltaRecipeJsonHelper.ingredient(json, "secondary_ingredient");
            int secondaryCount = MoltaRecipeJsonHelper.getInt(json, "secondary_count", 0);
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 80);
            return new SteamSmeltingRecipe(recipeId, primaryIngredient, primaryCount,
                    secondaryIngredient, secondaryCount, result, ticks);
        }

        @Override
        public @Nullable SteamSmeltingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient primaryIngredient = MoltaRecipeJsonHelper.readIngredient(buf);
            int primaryCount = buf.readVarInt();
            Ingredient secondaryIngredient = MoltaRecipeJsonHelper.readIngredient(buf);
            int secondaryCount = buf.readVarInt();
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            int ticks = buf.readVarInt();
            return new SteamSmeltingRecipe(recipeId, primaryIngredient, primaryCount,
                    secondaryIngredient, secondaryCount, result, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SteamSmeltingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.primaryIngredient);
            buf.writeVarInt(recipe.primaryCount);
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.secondaryIngredient);
            buf.writeVarInt(recipe.secondaryCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
