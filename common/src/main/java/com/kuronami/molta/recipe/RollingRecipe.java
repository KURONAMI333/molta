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

public class RollingRecipe implements Recipe<RollingRecipeInput> {
    private final Ingredient input;
    private final int inputCount;
    private final ItemStack result;
    private final int ticks;

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result) {
        this(input, inputCount, result, 60);
    }

    @Override
    public boolean matches(RollingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && stack.getCount() >= inputCount && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(RollingRecipeInput input, HolderLookup.Provider registries) {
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
        return ModRecipeSerializers.ROLLING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.ROLLING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<RollingRecipe> {
        private final MapCodec<RollingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks)
        ).apply(instance, RollingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, RollingRecipe> streamCodec = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.input,
                ByteBufCodecs.VAR_INT, r -> r.inputCount,
                ItemStack.STREAM_CODEC, r -> r.result,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                RollingRecipe::new);

        @Override
        public MapCodec<RollingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RollingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
