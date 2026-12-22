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

import javax.annotation.Nullable;
import java.util.Optional;

public class SawingRecipe implements Recipe<SawingRecipeInput> {
    private final @Nullable Ingredient input;
    private final @Nullable ItemStackTemplate output;
    private final @Nullable ItemStackTemplate secondaryOutput;
    private final float secondaryChance;
    private final int ticks;

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, toTemplate(output), toTemplate(secondaryOutput), secondaryChance, ticks);
    }

    private SawingRecipe(@Nullable Ingredient input, @Nullable ItemStackTemplate output,
            @Nullable ItemStackTemplate secondaryOutput, float secondaryChance, int ticks) {
        this.input = input;
        this.output = output;
        this.secondaryOutput = secondaryOutput;
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
    }

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput, float secondaryChance) {
        this(input, output, secondaryOutput, secondaryChance, 40);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(SawingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input != null && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(SawingRecipeInput input) {
        return materialize(output);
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
    public RecipeSerializer<? extends Recipe<SawingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.SAWING.get();
    }

    @Override
    public RecipeType<? extends Recipe<SawingRecipeInput>> getType() {
        return ModRecipeTypes.SAWING.get();
    }

    @Nullable
    public Ingredient getInput() {
        return input;
    }

    public ItemStack getOutput() {
        return materialize(output);
    }

    public ItemStack getSecondaryOutput() {
        return materialize(secondaryOutput);
    }

    public float getSecondaryChance() {
        return secondaryChance;
    }

    public int getTicks() {
        return ticks;
    }

    public static final class Serializer {
        public static final MapCodec<SawingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                ItemStackTemplate.CODEC.fieldOf("output").forGetter(r -> r.output),
                ItemStackTemplate.CODEC.optionalFieldOf("secondary_output")
                        .forGetter(r -> Optional.ofNullable(r.secondaryOutput)),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(r -> r.secondaryChance),
                Codec.INT.optionalFieldOf("ticks", 40).forGetter(r -> r.ticks)
        ).apply(instance, (input, output, secondaryOutput, secondaryChance, ticks) ->
                new SawingRecipe(input, output, secondaryOutput.orElse(null), secondaryChance, ticks)));

        public static final StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                ItemStackTemplate.STREAM_CODEC, r -> r.output,
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), r -> Optional.ofNullable(r.secondaryOutput),
                ByteBufCodecs.FLOAT, r -> r.secondaryChance,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                (input, output, secondaryOutput, secondaryChance, ticks) ->
                        new SawingRecipe(input, output, secondaryOutput.orElse(null), secondaryChance, ticks));

        public static RecipeSerializer<SawingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
