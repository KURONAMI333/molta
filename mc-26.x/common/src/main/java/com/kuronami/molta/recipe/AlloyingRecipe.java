package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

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
        if (a.is(inputA) && a.getAmount() >= amountA
                && b.is(inputB) && b.getAmount() >= amountB) {
            return new int[] {amountA, amountB};
        }
        if (b.is(inputA) && b.getAmount() >= amountA
                && a.is(inputB) && a.getAmount() >= amountB) {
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
    public ItemStack assemble(AlloyingRecipeInput input) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean showNotification() {
        return true;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.create();
    }

    @Override
    public RecipeSerializer<? extends Recipe<AlloyingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.ALLOYING.get();
    }

    @Override
    public RecipeType<? extends Recipe<AlloyingRecipeInput>> getType() {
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
                (buf, tag) -> buf.writeIdentifier(tag.location()),
                buf -> TagKey.create(Registries.FLUID, buf.readIdentifier()));
    }

    public static final class Serializer {
        public static final MapCodec<AlloyingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TagKey.codec(Registries.FLUID).fieldOf("input_a").forGetter(r -> r.inputA),
                Codec.INT.fieldOf("amount_a").forGetter(r -> r.amountA),
                TagKey.codec(Registries.FLUID).fieldOf("input_b").forGetter(r -> r.inputB),
                Codec.INT.fieldOf("amount_b").forGetter(r -> r.amountB),
                MoltaFluidStack.CODEC.fieldOf("output").forGetter(r -> r.output),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks)
        ).apply(instance, AlloyingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, AlloyingRecipe> STREAM_CODEC = StreamCodec.composite(
                fluidTagStream(), r -> r.inputA,
                ByteBufCodecs.VAR_INT, r -> r.amountA,
                fluidTagStream(), r -> r.inputB,
                ByteBufCodecs.VAR_INT, r -> r.amountB,
                MoltaFluidStack.STREAM_CODEC, r -> r.output,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                AlloyingRecipe::new);

        public static RecipeSerializer<AlloyingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
