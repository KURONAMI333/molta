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

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private final Ingredient input;
    private final ItemStack primaryOutput;
    private final ItemStack bonusPrimaryNugget;
    private final float bonusPrimaryChance;
    private final ItemStack bonusByproductNugget;
    private final float bonusByproductChance;
    private final int waterMb;
    private final int ticks;

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.primaryOutput = primaryOutput == null ? ItemStack.EMPTY : primaryOutput;
        this.bonusPrimaryNugget = bonusPrimaryNugget == null ? ItemStack.EMPTY : bonusPrimaryNugget;
        this.bonusPrimaryChance = Math.max(0.0F, Math.min(1.0F, bonusPrimaryChance));
        this.bonusByproductNugget = bonusByproductNugget == null ? ItemStack.EMPTY : bonusByproductNugget;
        this.bonusByproductChance = Math.max(0.0F, Math.min(1.0F, bonusByproductChance));
        this.waterMb = Math.max(0, waterMb);
        this.ticks = Math.max(1, ticks);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, 1000, 100);
    }

    @Override
    public boolean matches(WashingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(WashingRecipeInput input, HolderLookup.Provider registries) {
        return primaryOutput.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return primaryOutput;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.WASHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.WASHING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public ItemStack getPrimaryOutput() {
        return primaryOutput;
    }

    public ItemStack getBonusPrimaryNugget() {
        return bonusPrimaryNugget;
    }

    public float getBonusPrimaryChance() {
        return bonusPrimaryChance;
    }

    public ItemStack getBonusByproductNugget() {
        return bonusByproductNugget;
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

    public static class Serializer implements RecipeSerializer<WashingRecipe> {
        private final MapCodec<WashingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                ItemStack.CODEC.fieldOf("primary_output").forGetter(r -> r.primaryOutput),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("bonus_primary_nugget", ItemStack.EMPTY).forGetter(r -> r.bonusPrimaryNugget),
                Codec.FLOAT.optionalFieldOf("bonus_primary_chance", 0.0F).forGetter(r -> r.bonusPrimaryChance),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("bonus_byproduct_nugget", ItemStack.EMPTY).forGetter(r -> r.bonusByproductNugget),
                Codec.FLOAT.optionalFieldOf("bonus_byproduct_chance", 0.0F).forGetter(r -> r.bonusByproductChance),
                Codec.INT.optionalFieldOf("water_mb", 1000).forGetter(r -> r.waterMb),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(r -> r.ticks)
        ).apply(instance, WashingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ItemStack.STREAM_CODEC.encode(buf, r.primaryOutput);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.bonusPrimaryNugget);
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusPrimaryChance);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.bonusByproductNugget);
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusByproductChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.waterMb);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                },
                buf -> new WashingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStack.STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public MapCodec<WashingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
