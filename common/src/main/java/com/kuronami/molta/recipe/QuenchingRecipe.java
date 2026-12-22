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

/**
 * Quenching bath recipe: one item input plus a quench fluid produce one
 * item output. The bath itself consumes superheated steam while working.
 */
public class QuenchingRecipe implements Recipe<QuenchingRecipeInput> {
    private final Ingredient input;
    private final int inputCount;
    private final MoltaFluidStack quenchFluid;
    private final ItemStack result;
    private final int ticks;

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.quenchFluid = quenchFluid == null ? MoltaFluidStack.EMPTY : quenchFluid.copy();
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
    }

    @Override
    public boolean matches(QuenchingRecipeInput input, Level level) {
        ItemStack item = input.item();
        if (item.isEmpty() || item.getCount() < inputCount || !this.input.test(item)) {
            return false;
        }
        MoltaFluidStack fluid = input.fluid();
        return !fluid.isEmpty() && fluid.isFluidEqual(quenchFluid)
                && fluid.getAmount() >= quenchFluid.getAmount();
    }

    @Override
    public ItemStack assemble(QuenchingRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.QUENCHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.QUENCHING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public MoltaFluidStack getQuenchFluid() {
        return quenchFluid.copy();
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<QuenchingRecipe> {
        private final MapCodec<QuenchingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                MoltaFluidStack.CODEC.fieldOf("quench_fluid").forGetter(r -> r.quenchFluid),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks)
        ).apply(instance, QuenchingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> streamCodec = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                ByteBufCodecs.VAR_INT, r -> r.inputCount,
                MoltaFluidStack.STREAM_CODEC, r -> r.quenchFluid,
                ItemStack.STREAM_CODEC, r -> r.result,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                QuenchingRecipe::new);

        @Override
        public MapCodec<QuenchingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
