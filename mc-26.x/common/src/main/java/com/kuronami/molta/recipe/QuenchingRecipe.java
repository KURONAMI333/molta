package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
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
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;

import javax.annotation.Nullable;
import java.util.Optional;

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
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks) {
        this(input, inputCount, quenchFluid, toTemplate(result), ticks, Optional.empty(), 0.0F, 0.0F);
    }

    private QuenchingRecipe(@Nullable Ingredient input, int inputCount, MoltaFluidStack quenchFluid,
            @Nullable ItemStackTemplate result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.quenchFluid = quenchFluid == null ? MoltaFluidStack.EMPTY : quenchFluid.copy();
        this.result = result;
        this.ticks = Math.max(1, ticks);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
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
        if (fluid.isEmpty()) {
            return false;
        }
        boolean fluidMatches = inputFluidTag.isPresent()
                ? fluid.is(inputFluidTag.get())
                : fluid.isFluidEqual(quenchFluid);
        return fluidMatches && fluid.getAmount() >= quenchFluid.getAmount();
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

    public Optional<TagKey<Fluid>> getInputFluidTag() {
        return inputFluidTag;
    }

    public float minBar() {
        return minBar;
    }

    public float maxBar() {
        return maxBar;
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TagKey<Fluid>> fluidTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeIdentifier(tag.location()),
                buf -> TagKey.create(Registries.FLUID, buf.readIdentifier()));
    }

    public static final class Serializer {
        public static final MapCodec<QuenchingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                MoltaFluidStack.CODEC.fieldOf("quench_fluid").forGetter(r -> r.quenchFluid),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks),
                TagKey.codec(Registries.FLUID).optionalFieldOf("input_fluid_tag").forGetter(r -> r.inputFluidTag),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, (input, inputCount, quenchFluid, result, ticks, inputFluidTag, minBar, maxBar) ->
                new QuenchingRecipe(input, inputCount, quenchFluid, result, ticks, inputFluidTag, minBar, maxBar)));

        public static final StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputCount);
                    MoltaFluidStack.STREAM_CODEC.encode(buf, r.quenchFluid);
                    ItemStackTemplate.STREAM_CODEC.encode(buf, r.result);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.optional(fluidTagStream()).encode(buf, r.inputFluidTag);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new QuenchingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        MoltaFluidStack.STREAM_CODEC.decode(buf),
                        ItemStackTemplate.STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(fluidTagStream()).decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        public static RecipeSerializer<QuenchingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
