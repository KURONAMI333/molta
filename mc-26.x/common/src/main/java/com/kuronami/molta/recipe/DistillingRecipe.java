package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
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

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Distillation alembic recipe: two item inputs (the second may be absent)
 * plus a fluid tank input produce a fluid tank output, an item output, or
 * both. The alembic itself consumes superheated steam while working.
 */
public class DistillingRecipe implements Recipe<DistillingRecipeInput> {
    private final @Nullable Ingredient inputA;
    private final int inputACount;
    private final @Nullable Ingredient inputB;
    private final int inputBCount;
    private final MoltaFluidStack inputFluid;
    private final MoltaFluidStack outputFluid;
    private final @Nullable ItemStackTemplate result;
    private final int ticks;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public DistillingRecipe(Ingredient inputA, int inputACount, Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks) {
        this(inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, toTemplate(result), ticks,
                Optional.empty(), 0.0F, 0.0F);
    }

    private DistillingRecipe(@Nullable Ingredient inputA, int inputACount, @Nullable Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid,
            @Nullable ItemStackTemplate result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.inputA = inputA;
        this.inputACount = Math.max(0, inputACount);
        this.inputB = inputB;
        this.inputBCount = Math.max(0, inputBCount);
        this.inputFluid = inputFluid == null ? MoltaFluidStack.EMPTY : inputFluid.copy();
        this.outputFluid = outputFluid == null ? MoltaFluidStack.EMPTY : outputFluid.copy();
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
    public boolean matches(DistillingRecipeInput input, Level level) {
        ItemStack a = input.itemA();
        if (a.isEmpty() || a.getCount() < inputACount || inputA == null || !inputA.test(a)) {
            return false;
        }
        if (inputBCount > 0) {
            ItemStack b = input.itemB();
            if (b.isEmpty() || b.getCount() < inputBCount || inputB == null || !inputB.test(b)) {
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
    public ItemStack assemble(DistillingRecipeInput input) {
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
        if (inputA != null) {
            list.add(inputA);
        }
        if (inputB != null) {
            list.add(inputB);
        }
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<DistillingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.DISTILLING.get();
    }

    @Override
    public RecipeType<? extends Recipe<DistillingRecipeInput>> getType() {
        return ModRecipeTypes.DISTILLING.get();
    }

    @Nullable
    public Ingredient getInputA() {
        return inputA;
    }

    public int getInputACount() {
        return inputACount;
    }

    @Nullable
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
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_STACK_STREAM =
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

        public static final MapCodec<DistillingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input_a").forGetter(r -> r.inputA),
                Codec.INT.optionalFieldOf("input_a_count", 1).forGetter(r -> r.inputACount),
                Ingredient.CODEC.optionalFieldOf("input_b").forGetter(r -> Optional.ofNullable(r.inputB)),
                Codec.INT.optionalFieldOf("input_b_count", 0).forGetter(r -> r.inputBCount),
                MoltaFluidStack.CODEC.fieldOf("input_fluid").forGetter(r -> r.inputFluid),
                MoltaFluidStack.CODEC.optionalFieldOf("output_fluid", MoltaFluidStack.EMPTY)
                        .forGetter(r -> r.outputFluid),
                ItemStackTemplate.CODEC.optionalFieldOf("result_item")
                        .forGetter(r -> Optional.ofNullable(r.result)),
                Codec.INT.optionalFieldOf("ticks", 120).forGetter(r -> r.ticks),
                TagKey.codec(Registries.FLUID).optionalFieldOf("input_fluid_tag").forGetter(r -> r.inputFluidTag),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, (inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, result, ticks,
                inputFluidTag, minBar, maxBar) ->
                new DistillingRecipe(inputA, inputACount, inputB.orElse(null), inputBCount,
                        inputFluid, outputFluid, result.orElse(null), ticks, inputFluidTag, minBar, maxBar)));

        public static final StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.inputA);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputACount);
                    Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.encode(buf, Optional.ofNullable(r.inputB));
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputBCount);
                    MoltaFluidStack.STREAM_CODEC.encode(buf, r.inputFluid);
                    MoltaFluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.outputFluid);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.result));
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.optional(fluidTagStream()).encode(buf, r.inputFluidTag);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new DistillingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.decode(buf).orElse(null),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        MoltaFluidStack.STREAM_CODEC.decode(buf),
                        MoltaFluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(fluidTagStream()).decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        public static RecipeSerializer<DistillingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
