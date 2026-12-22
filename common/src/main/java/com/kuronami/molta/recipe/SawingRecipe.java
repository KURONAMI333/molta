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

public class SawingRecipe implements Recipe<SawingRecipeInput> {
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

    @Override
    public boolean matches(SawingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(SawingRecipeInput input, HolderLookup.Provider registries) {
        return output.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return output;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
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
        private final MapCodec<SawingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                ItemStack.CODEC.fieldOf("output").forGetter(r -> r.output),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("secondary_output", ItemStack.EMPTY).forGetter(r -> r.secondaryOutput),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(r -> r.secondaryChance),
                Codec.INT.optionalFieldOf("ticks", 40).forGetter(r -> r.ticks)
        ).apply(instance, SawingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> streamCodec = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                ItemStack.STREAM_CODEC, r -> r.output,
                ItemStack.OPTIONAL_STREAM_CODEC, r -> r.secondaryOutput,
                ByteBufCodecs.FLOAT, r -> r.secondaryChance,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                SawingRecipe::new);

        @Override
        public MapCodec<SawingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
