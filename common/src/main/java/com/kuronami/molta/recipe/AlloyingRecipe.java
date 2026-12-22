package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;

import javax.annotation.Nullable;

public class AlloyingRecipe implements Recipe<AlloyingRecipeInput> {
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
    public ItemStack assemble(AlloyingRecipeInput input, HolderLookup.Provider registries) {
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
        return NonNullList.create();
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

    public static StreamCodec<RegistryFriendlyByteBuf, TagKey<Fluid>> fluidTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeResourceLocation(tag.location()),
                buf -> TagKey.create(Registries.FLUID, buf.readResourceLocation()));
    }

    public static class Serializer implements RecipeSerializer<AlloyingRecipe> {
        private final MapCodec<AlloyingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TagKey.codec(Registries.FLUID).fieldOf("input_a").forGetter(r -> r.inputA),
                Codec.INT.fieldOf("amount_a").forGetter(r -> r.amountA),
                TagKey.codec(Registries.FLUID).fieldOf("input_b").forGetter(r -> r.inputB),
                Codec.INT.fieldOf("amount_b").forGetter(r -> r.amountB),
                MoltaFluidStack.CODEC.fieldOf("output").forGetter(r -> r.output),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks)
        ).apply(instance, AlloyingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, AlloyingRecipe> streamCodec = StreamCodec.composite(
                fluidTagStream(), r -> r.inputA,
                ByteBufCodecs.VAR_INT, r -> r.amountA,
                fluidTagStream(), r -> r.inputB,
                ByteBufCodecs.VAR_INT, r -> r.amountB,
                MoltaFluidStack.STREAM_CODEC, r -> r.output,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                AlloyingRecipe::new);

        @Override
        public MapCodec<AlloyingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, AlloyingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
