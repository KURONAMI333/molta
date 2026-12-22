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

public class SawingRecipe implements Recipe<SawingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "sawing/unbound");
    private final Ingredient input;
    private final ItemStack output;
    private final ItemStack secondaryOutput;
    private final float secondaryChance;
    private final int ticks;

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.output = output == null ? ItemStack.EMPTY : output;
        this.secondaryOutput = secondaryOutput == null ? ItemStack.EMPTY : secondaryOutput;
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
    }

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput, float secondaryChance) {
        this(input, output, secondaryOutput, secondaryChance, 40);
    }

    public SawingRecipe(ResourceLocation id, Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, output, secondaryOutput, secondaryChance, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(SawingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(SawingRecipeInput input, RegistryAccess registries) {
        return output.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return output;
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
        return ModRecipeSerializers.SAWING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.SAWING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public ItemStack getOutput() {
        return output;
    }

    public ItemStack getSecondaryOutput() {
        return secondaryOutput;
    }

    public float getSecondaryChance() {
        return secondaryChance;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<SawingRecipe> {

        @Override
        public SawingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack output = MoltaRecipeJsonHelper.itemStack(json, "output");
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.itemStack(json, "secondary_output");
            float secondaryChance = MoltaRecipeJsonHelper.getFloat(json, "secondary_chance", 0.0F);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 40);
            return new SawingRecipe(recipeId, input, output, secondaryOutput, secondaryChance, ticks);
        }

        @Override
        public @Nullable SawingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack output = MoltaRecipeJsonHelper.readItemStack(buf);
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            float secondaryChance = buf.readFloat();
            int ticks = buf.readVarInt();
            return new SawingRecipe(recipeId, input, output, secondaryOutput, secondaryChance, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SawingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.output);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.secondaryOutput);
            buf.writeFloat(recipe.secondaryChance);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
