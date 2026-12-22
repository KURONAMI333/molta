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
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;

public class AlloyingRecipe implements Recipe<AlloyingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "alloying/unbound");
    private final TagKey<Fluid> inputA;
    private final int amountA;
    private final TagKey<Fluid> inputB;
    private final int amountB;
    private final MoltaFluidStack output;
    private final int ticks;

    public AlloyingRecipe(TagKey<Fluid> inputA, int amountA, TagKey<Fluid> inputB, int amountB,
            MoltaFluidStack output, int ticks) {
        this.inputA = inputA;
        this.amountA = Math.max(1, amountA);
        this.inputB = inputB;
        this.amountB = Math.max(1, amountB);
        this.output = output == null ? MoltaFluidStack.EMPTY : output.copy();
        this.ticks = Math.max(1, ticks);
    }

    public AlloyingRecipe(ResourceLocation id, TagKey<Fluid> inputA, int amountA, TagKey<Fluid> inputB,
            int amountB, MoltaFluidStack output, int ticks) {
        this(inputA, amountA, inputB, amountB, output, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    /** Returns {amount drained from tank A, amount drained from tank B}, or null when no match. */
    @Nullable
    public int[] matchAmounts(AlloyingRecipeInput input) {
        MoltaFluidStack a = input.fluidA();
        MoltaFluidStack b = input.fluidB();
        if (a.isEmpty() || b.isEmpty()) {
            return null;
        }
        if (a.getFluid().is(inputA) && a.getAmount() >= amountA
                && b.getFluid().is(inputB) && b.getAmount() >= amountB) {
            return new int[] {amountA, amountB};
        }
        if (b.getFluid().is(inputA) && b.getAmount() >= amountA
                && a.getFluid().is(inputB) && a.getAmount() >= amountB) {
            // Input tanks are swapped relative to A/B: drain B's fluid as A amount.
            return new int[] {amountB, amountA};
        }
        return null;
    }

    @Override
    public boolean matches(AlloyingRecipeInput input, Level level) {
        return matchAmounts(input) != null;
    }

    @Override
    public ItemStack assemble(AlloyingRecipeInput input, RegistryAccess registries) {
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
        return NonNullList.create();
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.ALLOYING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.ALLOYING.get();
    }

    public TagKey<Fluid> getInputA() {
        return inputA;
    }

    public int getAmountA() {
        return amountA;
    }

    public TagKey<Fluid> getInputB() {
        return inputB;
    }

    public int getAmountB() {
        return amountB;
    }

    public MoltaFluidStack getOutput() {
        return output.copy();
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<AlloyingRecipe> {

        @Override
        public AlloyingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            TagKey<Fluid> inputA = MoltaRecipeJsonHelper.fluidTag(json, "input_a");
            int amountA = MoltaRecipeJsonHelper.getInt(json, "amount_a", 0);
            TagKey<Fluid> inputB = MoltaRecipeJsonHelper.fluidTag(json, "input_b");
            int amountB = MoltaRecipeJsonHelper.getInt(json, "amount_b", 0);
            MoltaFluidStack output = MoltaRecipeJsonHelper.fluidStack(json, "output");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 60);
            return new AlloyingRecipe(recipeId, inputA, amountA, inputB, amountB, output, ticks);
        }

        @Override
        public @Nullable AlloyingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            TagKey<Fluid> inputA = MoltaRecipeJsonHelper.readFluidTag(buf);
            int amountA = buf.readVarInt();
            TagKey<Fluid> inputB = MoltaRecipeJsonHelper.readFluidTag(buf);
            int amountB = buf.readVarInt();
            MoltaFluidStack output = MoltaRecipeJsonHelper.readFluidStack(buf);
            int ticks = buf.readVarInt();
            return new AlloyingRecipe(recipeId, inputA, amountA, inputB, amountB, output, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, AlloyingRecipe recipe) {
            MoltaRecipeJsonHelper.writeFluidTag(buf, recipe.inputA);
            buf.writeVarInt(recipe.amountA);
            MoltaRecipeJsonHelper.writeFluidTag(buf, recipe.inputB);
            buf.writeVarInt(recipe.amountB);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.output);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
