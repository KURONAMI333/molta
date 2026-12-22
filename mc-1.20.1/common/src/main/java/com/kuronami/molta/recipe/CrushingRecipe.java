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

public class CrushingRecipe implements Recipe<CrushingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "crushing/unbound");
    private final Ingredient input;
    private final ItemStack primaryOutput;
    private final ItemStack secondaryOutput;
    private final float secondaryChance;
    private final int ticks;

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.primaryOutput = primaryOutput == null ? ItemStack.EMPTY : primaryOutput;
        this.secondaryOutput = secondaryOutput == null ? ItemStack.EMPTY : secondaryOutput;
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
    }

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput, float secondaryChance) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, 100);
    }

    public CrushingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(CrushingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(CrushingRecipeInput input, RegistryAccess registries) {
        return primaryOutput.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return primaryOutput;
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
        return ModRecipeSerializers.CRUSHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.CRUSHING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public ItemStack getPrimaryOutput() {
        return primaryOutput;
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

    public static class Serializer implements RecipeSerializer<CrushingRecipe> {

        @Override
        public CrushingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack primaryOutput = MoltaRecipeJsonHelper.itemStack(json, "primary_output");
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.itemStack(json, "secondary_output");
            float secondaryChance = MoltaRecipeJsonHelper.getFloat(json, "secondary_chance", 0.0F);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 100);
            return new CrushingRecipe(recipeId, input, primaryOutput, secondaryOutput, secondaryChance, ticks);
        }

        @Override
        public @Nullable CrushingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack primaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            float secondaryChance = buf.readFloat();
            int ticks = buf.readVarInt();
            return new CrushingRecipe(recipeId, input, primaryOutput, secondaryOutput, secondaryChance, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CrushingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.primaryOutput);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.secondaryOutput);
            buf.writeFloat(recipe.secondaryChance);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
