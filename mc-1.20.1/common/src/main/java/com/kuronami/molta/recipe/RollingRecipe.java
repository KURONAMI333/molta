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

public class RollingRecipe implements Recipe<RollingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "rolling/unbound");
    private final Ingredient input;
    private final int inputCount;
    private final ItemStack result;
    private final int ticks;

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result) {
        this(input, inputCount, result, 60);
    }

    public RollingRecipe(ResourceLocation id, Ingredient input, int inputCount, ItemStack result, int ticks) {
        this(input, inputCount, result, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(RollingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && stack.getCount() >= inputCount && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(RollingRecipeInput input, RegistryAccess registries) {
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
        list.add(input);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.ROLLING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.ROLLING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<RollingRecipe> {

        @Override
        public RollingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            int inputCount = MoltaRecipeJsonHelper.getInt(json, "input_count", 1);
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 60);
            return new RollingRecipe(recipeId, input, inputCount, result, ticks);
        }

        @Override
        public @Nullable RollingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputCount = buf.readVarInt();
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            int ticks = buf.readVarInt();
            return new RollingRecipe(recipeId, input, inputCount, result, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, RollingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            buf.writeVarInt(recipe.inputCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
