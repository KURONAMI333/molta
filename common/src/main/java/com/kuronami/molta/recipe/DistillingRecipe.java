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
 * Distillation alembic recipe: two item inputs (the second may be absent)
 * plus a fluid tank input produce a fluid tank output, an item output, or
 * both. The alembic itself consumes superheated steam while working.
 */
public class DistillingRecipe implements Recipe<DistillingRecipeInput> {
    private final Ingredient inputA;
    private final int inputACount;
    private final Ingredient inputB;
    private final int inputBCount;
    private final MoltaFluidStack inputFluid;
    private final MoltaFluidStack outputFluid;
    private final ItemStack result;
    private final int ticks;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public DistillingRecipe(Ingredient inputA, int inputACount, Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks) {
        this(inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, result, ticks,
                Optional.empty(), 0.0F, 0.0F);
    }

    public DistillingRecipe(Ingredient inputA, int inputACount, Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.inputA = inputA == null ? Ingredient.EMPTY : inputA;
        this.inputACount = Math.max(0, inputACount);
        this.inputB = inputB == null ? Ingredient.EMPTY : inputB;
        this.inputBCount = Math.max(0, inputBCount);
        this.inputFluid = inputFluid == null ? MoltaFluidStack.EMPTY : inputFluid.copy();
        this.outputFluid = outputFluid == null ? MoltaFluidStack.EMPTY : outputFluid.copy();
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.ticks = Math.max(1, ticks);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    @Override
    public boolean matches(DistillingRecipeInput input, Level level) {
        ItemStack a = input.itemA();
        if (a.isEmpty() || a.getCount() < inputACount || !inputA.test(a)) {
            return false;
        }
        if (inputBCount > 0) {
            ItemStack b = input.itemB();
            if (b.isEmpty() || b.getCount() < inputBCount || !inputB.test(b)) {
                return false;
            }
        }
        MoltaFluidStack fluid = input.fluid();
        if (fluid.isEmpty()) {
            return false;
        }
        boolean fluidMatches = inputFluidTag.isPresent()
                ? fluid.is(inputFluidTag.get())
                : fluid.is(inputFluid.getFluid());
        return fluidMatches && fluid.getAmount() >= inputFluid.getAmount();
    }

    @Override
    public ItemStack assemble(DistillingRecipeInput input, HolderLookup.Provider registries) {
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
        list.add(inputA);
        list.add(inputB);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DISTILLING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DISTILLING.get();
    }

    public Ingredient getInputA() {
        return inputA;
    }

    public int getInputACount() {
        return inputACount;
    }

    public Ingredient getInputB() {
        return inputB;
    }

    public int getInputBCount() {
        return inputBCount;
    }

    public MoltaFluidStack getInputFluid() {
        return inputFluid.copy();
    }

    public MoltaFluidStack getOutputFluid() {
        return outputFluid.copy();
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

    public static class Serializer implements RecipeSerializer<DistillingRecipe> {
        private final MapCodec<DistillingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input_a").forGetter(r -> r.inputA),
                Codec.INT.optionalFieldOf("input_a_count", 1).forGetter(r -> r.inputACount),
                Ingredient.CODEC.optionalFieldOf("input_b", Ingredient.EMPTY).forGetter(r -> r.inputB),
                Codec.INT.optionalFieldOf("input_b_count", 0).forGetter(r -> r.inputBCount),
                MoltaFluidStack.CODEC.fieldOf("input_fluid").forGetter(r -> r.inputFluid),
                MoltaFluidStack.CODEC.optionalFieldOf("output_fluid", MoltaFluidStack.EMPTY).forGetter(r -> r.outputFluid),
                ItemStack.CODEC.optionalFieldOf("result_item", ItemStack.EMPTY).forGetter(r -> r.result),
                Codec.INT.optionalFieldOf("ticks", 120).forGetter(r -> r.ticks),
                TagKey.codec(Registries.FLUID).optionalFieldOf("input_fluid_tag").forGetter(r -> r.inputFluidTag),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, DistillingRecipe::new));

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

        private final StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.inputA);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputACount);
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.inputB);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputBCount);
                    MoltaFluidStack.STREAM_CODEC.encode(buf, r.inputFluid);
                    MoltaFluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.outputFluid);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    fluidTagStream().encode(buf, r.inputFluidTag);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new DistillingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        MoltaFluidStack.STREAM_CODEC.decode(buf),
                        MoltaFluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        fluidTagStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        @Override
        public MapCodec<DistillingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
