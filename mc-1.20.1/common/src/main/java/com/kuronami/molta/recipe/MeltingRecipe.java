package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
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

public class MeltingRecipe implements Recipe<MeltingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "melting/unbound");
    private final Ingredient input;
    private final MoltaFluidStack output;
    private final int ticks;

    public MeltingRecipe(Ingredient input, MoltaFluidStack output, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.output = output == null ? MoltaFluidStack.EMPTY : output.copy();
        this.ticks = Math.max(1, ticks);
    }

    public MeltingRecipe(ResourceLocation id, Ingredient input, MoltaFluidStack output, int ticks) {
        this(input, output, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(MeltingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(MeltingRecipeInput input, RegistryAccess registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return ItemStack.EMPTY;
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
        return ModRecipeSerializers.MELTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.MELTING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public MoltaFluidStack getOutput() {
        return output.copy();
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<MeltingRecipe> {

        @Override
        public MeltingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            MoltaFluidStack output = MoltaRecipeJsonHelper.fluidStack(json, "output");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 80);
            return new MeltingRecipe(recipeId, input, output, ticks);
        }

        @Override
        public @Nullable MeltingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            MoltaFluidStack output = MoltaRecipeJsonHelper.readFluidStack(buf);
            int ticks = buf.readVarInt();
            return new MeltingRecipe(recipeId, input, output, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, MeltingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.output);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
