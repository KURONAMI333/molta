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

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private final @Nullable Ingredient primaryIngredient;
    private final int primaryCount;
    private final @Nullable Ingredient secondaryIngredient;
    private final int secondaryCount;
    private final @Nullable ItemStackTemplate result;
    private final int ticks;

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, toTemplate(result), ticks);
    }

    private SteamSmeltingRecipe(@Nullable Ingredient primaryIngredient, int primaryCount,
            @Nullable Ingredient secondaryIngredient, int secondaryCount,
            @Nullable ItemStackTemplate result, int ticks) {
        this.primaryIngredient = primaryIngredient;
        this.primaryCount = Math.max(1, primaryCount);
        this.secondaryIngredient = secondaryIngredient;
        this.secondaryCount = Math.max(0, secondaryCount);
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
    public boolean matches(SteamSmeltingRecipeInput input, Level level) {
        ItemStack primary = input.primary();
        if (primary.isEmpty() || primary.getCount() < primaryCount
                || primaryIngredient == null || !primaryIngredient.test(primary)) {
            return false;
        }
        if (secondaryCount <= 0) {
            return true;
        }
        ItemStack secondary = input.secondary();
        return !secondary.isEmpty() && secondary.getCount() >= secondaryCount
                && secondaryIngredient != null && secondaryIngredient.test(secondary);
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input) {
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
        if (primaryIngredient != null) {
            list.add(primaryIngredient);
        }
        if (secondaryCount > 0 && secondaryIngredient != null) {
            list.add(secondaryIngredient);
        }
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<SteamSmeltingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.STEAM_SMELTING.get();
    }

    @Override
    public RecipeType<? extends Recipe<SteamSmeltingRecipeInput>> getType() {
        return ModRecipeTypes.STEAM_SMELTING.get();
    }

    @Nullable
    public Ingredient getPrimaryIngredient() {
        return primaryIngredient;
    }

    public int getPrimaryCount() {
        return primaryCount;
    }

    @Nullable
    public Ingredient getSecondaryIngredient() {
        return secondaryIngredient;
    }

    public int getSecondaryCount() {
        return secondaryCount;
    }

    public ItemStack getResult() {
        return materialize(result);
    }

    public int getTicks() {
        return ticks;
    }

    public static final class Serializer {
        public static final MapCodec<SteamSmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("primary_ingredient").forGetter(r -> r.primaryIngredient),
                Codec.INT.optionalFieldOf("primary_count", 1).forGetter(r -> r.primaryCount),
                Ingredient.CODEC.optionalFieldOf("secondary_ingredient")
                        .forGetter(r -> Optional.ofNullable(r.secondaryIngredient)),
                Codec.INT.optionalFieldOf("secondary_count", 0).forGetter(r -> r.secondaryCount),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks)
        ).apply(instance, (primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result, ticks) ->
                new SteamSmeltingRecipe(primaryIngredient, primaryCount, secondaryIngredient.orElse(null),
                        secondaryCount, result, ticks)));

        public static final StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.primaryIngredient,
                ByteBufCodecs.VAR_INT, r -> r.primaryCount,
                Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC, r -> Optional.ofNullable(r.secondaryIngredient),
                ByteBufCodecs.VAR_INT, r -> r.secondaryCount,
                ItemStackTemplate.STREAM_CODEC, r -> r.result,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                (primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result, ticks) ->
                        new SteamSmeltingRecipe(primaryIngredient, primaryCount, secondaryIngredient.orElse(null),
                                secondaryCount, result, ticks));

        public static RecipeSerializer<SteamSmeltingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
