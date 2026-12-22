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

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private final Ingredient primaryIngredient;
    private final int primaryCount;
    private final Ingredient secondaryIngredient;
    private final int secondaryCount;
    private final ItemStack result;
    private final int ticks;

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this.primaryIngredient = primaryIngredient == null ? Ingredient.EMPTY : primaryIngredient;
        this.primaryCount = Math.max(1, primaryCount);
        this.secondaryIngredient = secondaryIngredient == null ? Ingredient.EMPTY : secondaryIngredient;
        this.secondaryCount = Math.max(0, secondaryCount);
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
    }

    @Override
    public boolean matches(SteamSmeltingRecipeInput input, Level level) {
        ItemStack primary = input.primary();
        if (primary.isEmpty() || primary.getCount() < primaryCount || !primaryIngredient.test(primary)) {
            return false;
        }
        if (secondaryCount <= 0) {
            return true;
        }
        ItemStack secondary = input.secondary();
        return !secondary.isEmpty() && secondary.getCount() >= secondaryCount && secondaryIngredient.test(secondary);
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input, HolderLookup.Provider registries) {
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
        list.add(primaryIngredient);
        if (secondaryCount > 0) {
            list.add(secondaryIngredient);
        }
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.STEAM_SMELTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.STEAM_SMELTING.get();
    }

    public Ingredient getPrimaryIngredient() {
        return primaryIngredient;
    }

    public int getPrimaryCount() {
        return primaryCount;
    }

    public Ingredient getSecondaryIngredient() {
        return secondaryIngredient;
    }

    public int getSecondaryCount() {
        return secondaryCount;
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public static class Serializer implements RecipeSerializer<SteamSmeltingRecipe> {
        private final MapCodec<SteamSmeltingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("primary_ingredient").forGetter(r -> r.primaryIngredient),
                Codec.INT.optionalFieldOf("primary_count", 1).forGetter(r -> r.primaryCount),
                Ingredient.CODEC.optionalFieldOf("secondary_ingredient", Ingredient.EMPTY).forGetter(r -> r.secondaryIngredient),
                Codec.INT.optionalFieldOf("secondary_count", 0).forGetter(r -> r.secondaryCount),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks)
        ).apply(instance, SteamSmeltingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> streamCodec = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.primaryIngredient,
                ByteBufCodecs.VAR_INT, r -> r.primaryCount,
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.secondaryIngredient,
                ByteBufCodecs.VAR_INT, r -> r.secondaryCount,
                ItemStack.STREAM_CODEC, r -> r.result,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                SteamSmeltingRecipe::new);

        @Override
        public MapCodec<SteamSmeltingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
