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

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private final @Nullable Ingredient input;
    private final @Nullable ItemStackTemplate primaryOutput;
    private final @Nullable ItemStackTemplate bonusPrimaryNugget;
    private final float bonusPrimaryChance;
    private final @Nullable ItemStackTemplate bonusByproductNugget;
    private final float bonusByproductChance;
    private final int waterMb;
    private final int ticks;

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this(input, toTemplate(primaryOutput), toTemplate(bonusPrimaryNugget), bonusPrimaryChance,
                toTemplate(bonusByproductNugget), bonusByproductChance, waterMb, ticks);
    }

    private WashingRecipe(@Nullable Ingredient input, @Nullable ItemStackTemplate primaryOutput,
            @Nullable ItemStackTemplate bonusPrimaryNugget, float bonusPrimaryChance,
            @Nullable ItemStackTemplate bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this.input = input;
        this.primaryOutput = primaryOutput;
        this.bonusPrimaryNugget = bonusPrimaryNugget;
        this.bonusPrimaryChance = Math.max(0.0F, Math.min(1.0F, bonusPrimaryChance));
        this.bonusByproductNugget = bonusByproductNugget;
        this.bonusByproductChance = Math.max(0.0F, Math.min(1.0F, bonusByproductChance));
        this.waterMb = Math.max(0, waterMb);
        this.ticks = Math.max(1, ticks);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, 1000, 100);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(WashingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input != null && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(WashingRecipeInput input) {
        return materialize(primaryOutput);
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
    public RecipeSerializer<? extends Recipe<WashingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.WASHING.get();
    }

    @Override
    public RecipeType<? extends Recipe<WashingRecipeInput>> getType() {
        return ModRecipeTypes.WASHING.get();
    }

    @Nullable
    public Ingredient getInput() {
        return input;
    }

    public ItemStack getPrimaryOutput() {
        return materialize(primaryOutput);
    }

    public ItemStack getBonusPrimaryNugget() {
        return materialize(bonusPrimaryNugget);
    }

    public float getBonusPrimaryChance() {
        return bonusPrimaryChance;
    }

    public ItemStack getBonusByproductNugget() {
        return materialize(bonusByproductNugget);
    }

    public float getBonusByproductChance() {
        return bonusByproductChance;
    }

    public int getWaterMb() {
        return waterMb;
    }

    public int getTicks() {
        return ticks;
    }

    public static final class Serializer {
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_STACK_STREAM =
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

        public static final MapCodec<WashingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                ItemStackTemplate.CODEC.fieldOf("primary_output").forGetter(r -> r.primaryOutput),
                ItemStackTemplate.CODEC.optionalFieldOf("bonus_primary_nugget")
                        .forGetter(r -> Optional.ofNullable(r.bonusPrimaryNugget)),
                Codec.FLOAT.optionalFieldOf("bonus_primary_chance", 0.0F).forGetter(r -> r.bonusPrimaryChance),
                ItemStackTemplate.CODEC.optionalFieldOf("bonus_byproduct_nugget")
                        .forGetter(r -> Optional.ofNullable(r.bonusByproductNugget)),
                Codec.FLOAT.optionalFieldOf("bonus_byproduct_chance", 0.0F).forGetter(r -> r.bonusByproductChance),
                Codec.INT.optionalFieldOf("water_mb", 1000).forGetter(r -> r.waterMb),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(r -> r.ticks)
        ).apply(instance, (input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, waterMb, ticks) ->
                new WashingRecipe(input, primaryOutput, bonusPrimaryNugget.orElse(null), bonusPrimaryChance,
                        bonusByproductNugget.orElse(null), bonusByproductChance, waterMb, ticks)));

        public static final StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ItemStackTemplate.STREAM_CODEC.encode(buf, r.primaryOutput);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.bonusPrimaryNugget));
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusPrimaryChance);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.bonusByproductNugget));
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusByproductChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.waterMb);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                },
                buf -> new WashingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStackTemplate.STREAM_CODEC.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.FLOAT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)));

        public static RecipeSerializer<WashingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
