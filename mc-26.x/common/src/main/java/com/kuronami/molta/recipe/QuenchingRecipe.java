package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import com.kuronami.molta.transfer.MoltaFluidStack;

import javax.annotation.Nullable;

/**
 * Quenching bath recipe: one item input plus a quench fluid produce one
 * item output. The bath itself consumes superheated steam while working.
 */
public class QuenchingRecipe implements Recipe<QuenchingRecipeInput> {
    private final @Nullable Ingredient input;
    private final int inputCount;
    private final MoltaFluidStack quenchFluid;
    private final @Nullable ItemStackTemplate result;
    private final int ticks;

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks) {
        this(input, inputCount, quenchFluid, toTemplate(result), ticks);
    }

    private QuenchingRecipe(@Nullable Ingredient input, int inputCount, MoltaFluidStack quenchFluid,
            @Nullable ItemStackTemplate result, int ticks) {
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.quenchFluid = quenchFluid == null ? MoltaFluidStack.EMPTY : quenchFluid.copy();
        this.result = result;
        this.ticks = Math.max(1, ticks);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(QuenchingRecipeInput input, Level level) {
        ItemStack item = input.item();
        if (item.isEmpty() || item.getCount() < inputCount || this.input == null || !this.input.test(item)) {
            return false;
        }
        MoltaFluidStack fluid = input.fluid();
        return !fluid.isEmpty() && fluid.isFluidEqual(quenchFluid)
                && fluid.getAmount() >= quenchFluid.getAmount();
    }

    @Override
    public ItemStack assemble(QuenchingRecipeInput input) {
        return materialize(result);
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
        NonNullList<Ingredient> list = NonNullList.create();
        if (input != null) {
            list.add(input);
        }
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<QuenchingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.QUENCHING.get();
    }

    @Override
    public RecipeType<? extends Recipe<QuenchingRecipeInput>> getType() {
        return ModRecipeTypes.QUENCHING.get();
    }

    @Nullable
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
        return materialize(result);
    }

    public int getTicks() {
        return ticks;
    }

    public static final class Serializer {
        public static final MapCodec<QuenchingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                MoltaFluidStack.CODEC.fieldOf("quench_fluid").forGetter(r -> r.quenchFluid),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks)
        ).apply(instance, (input, inputCount, quenchFluid, result, ticks) ->
                new QuenchingRecipe(input, inputCount, quenchFluid, result, ticks)));

        public static final StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                ByteBufCodecs.VAR_INT, r -> r.inputCount,
                MoltaFluidStack.STREAM_CODEC, r -> r.quenchFluid,
                ItemStackTemplate.STREAM_CODEC, r -> r.result,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                (input, inputCount, quenchFluid, result, ticks) ->
                        new QuenchingRecipe(input, inputCount, quenchFluid, result, ticks));

        public static RecipeSerializer<QuenchingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
