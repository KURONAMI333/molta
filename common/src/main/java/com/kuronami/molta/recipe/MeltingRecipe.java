package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import com.kuronami.molta.transfer.MoltaFluidStack;

public class MeltingRecipe implements Recipe<MeltingRecipeInput> {
    private final Ingredient input;
    private final MoltaFluidStack output;
    private final int ticks;

    public MeltingRecipe(Ingredient input, MoltaFluidStack output, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.output = output == null ? MoltaFluidStack.EMPTY : output.copy();
        this.ticks = Math.max(1, ticks);
    }

    @Override
    public boolean matches(MeltingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(MeltingRecipeInput input, HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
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
        private final MapCodec<MeltingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                MoltaFluidStack.CODEC.fieldOf("output").forGetter(r -> r.output),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks)
        ).apply(instance, MeltingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, MeltingRecipe> streamCodec = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                MoltaFluidStack.STREAM_CODEC, r -> r.output,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                MeltingRecipe::new);

        @Override
        public MapCodec<MeltingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MeltingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
