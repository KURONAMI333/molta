package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;
import java.util.Optional;

/**
 * Quenching bath recipe: one item input plus a quench fluid produce one
 * item output. The bath itself consumes superheated steam while working.
 */
public class QuenchingRecipe implements Recipe<QuenchingRecipeInput> {
    private final Ingredient input;
    private final int inputCount;
    private final MoltaFluidStack quenchFluid;
    private final ItemStack result;
    private final int ticks;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks) {
        this(input, inputCount, quenchFluid, result, ticks, Optional.empty(), 0.0F, 0.0F);
    }

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.quenchFluid = quenchFluid == null ? MoltaFluidStack.EMPTY : quenchFluid.copy();
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    @Override
    public boolean matches(QuenchingRecipeInput input, Level level) {
        ItemStack item = input.item();
        if (item.isEmpty() || item.getCount() < inputCount || !this.input.test(item)) {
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
    public ItemStack assemble(QuenchingRecipeInput input, HolderLookup.Provider registries) {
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
        return ModRecipeSerializers.QUENCHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.QUENCHING.get();
    }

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
        return result;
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

    public static class Serializer implements RecipeSerializer<QuenchingRecipe> {
        private final MapCodec<QuenchingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                MoltaFluidStack.CODEC.fieldOf("quench_fluid").forGetter(r -> r.quenchFluid),
                ItemStack.CODEC.fieldOf("result").forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks),
                TagKey.codec(Registries.FLUID).optionalFieldOf("input_fluid_tag").forGetter(r -> r.inputFluidTag),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, QuenchingRecipe::new));

        private static StreamCodec<RegistryFriendlyByteBuf, Optional<TagKey<Fluid>>> fluidTagStream() {
            return StreamCodec.of(
                    (buf, tag) -> {
                        buf.writeBoolean(tag.isPresent());
                        tag.ifPresent(t -> buf.writeResourceLocation(t.location()));
                    },
                    buf -> buf.readBoolean()
                            ? Optional.of(TagKey.create(Registries.FLUID, buf.readResourceLocation()))
                            : Optional.empty());
        }

        private final StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputCount);
                    MoltaFluidStack.STREAM_CODEC.encode(buf, r.quenchFluid);
                    ItemStack.STREAM_CODEC.encode(buf, r.result);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    fluidTagStream().encode(buf, r.inputFluidTag);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new QuenchingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        MoltaFluidStack.STREAM_CODEC.decode(buf),
                        ItemStack.STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        fluidTagStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        @Override
        public MapCodec<QuenchingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, QuenchingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
