package com.kuronami.molta.recipe;

import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Optional;

public class CastingRecipe implements Recipe<CastingRecipeInput> {
    private final TagKey<Fluid> fluid;
    private final int amount;
    private final Ingredient cast;
    private final ItemStack result;
    private final Optional<TagKey<Item>> resultTag;
    private final int ticks;

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks) {
        this.fluid = fluid;
        this.amount = Math.max(1, amount);
        this.cast = cast == null ? Ingredient.EMPTY : cast;
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.ticks = Math.max(1, ticks);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result, int ticks) {
        this(fluid, amount, cast, result, Optional.empty(), ticks);
    }

    @Override
    public boolean matches(CastingRecipeInput input, Level level) {
        FluidStack stack = input.fluid();
        if (stack.isEmpty() || !stack.getFluid().is(fluid) || stack.getAmount() < amount) {
            return false;
        }
        ItemStack castStack = input.cast();
        return !castStack.isEmpty() && cast.test(castStack);
    }

    /** Resolves the concrete result stack; empty when a result tag has no members in this level. */
    public ItemStack resolveResult(Level level) {
        if (!result.isEmpty()) {
            return result.copy();
        }
        if (resultTag.isPresent() && level != null) {
            var holderSet = level.registryAccess().registryOrThrow(Registries.ITEM).getTag(resultTag.get());
            if (holderSet.isPresent()) {
                Holder<Item> holder = holderSet.get().stream().findFirst().orElse(null);
                if (holder != null) {
                    return new ItemStack(holder.value());
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack assemble(CastingRecipeInput input, HolderLookup.Provider registries) {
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
        list.add(cast);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CASTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.CASTING.get();
    }

    public TagKey<Fluid> getFluid() {
        return fluid;
    }

    public int getAmount() {
        return amount;
    }

    public Ingredient getCast() {
        return cast;
    }

    public ItemStack getResult() {
        return result.copy();
    }

    public Optional<TagKey<Item>> getResultTag() {
        return resultTag;
    }

    public int getTicks() {
        return ticks;
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TagKey<Item>> itemTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeResourceLocation(tag.location()),
                buf -> TagKey.create(Registries.ITEM, buf.readResourceLocation()));
    }

    public static class Serializer implements RecipeSerializer<CastingRecipe> {
        private final MapCodec<CastingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TagKey.codec(Registries.FLUID).fieldOf("fluid").forGetter(r -> r.fluid),
                Codec.INT.fieldOf("amount").forGetter(r -> r.amount),
                Ingredient.CODEC_NONEMPTY.fieldOf("cast").forGetter(r -> r.cast),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(r -> r.result),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks)
        ).apply(instance, CastingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, CastingRecipe> streamCodec = StreamCodec.composite(
                AlloyingRecipe.fluidTagStream(), r -> r.fluid,
                ByteBufCodecs.VAR_INT, r -> r.amount,
                Ingredient.CONTENTS_STREAM_CODEC, r -> r.cast,
                ItemStack.OPTIONAL_STREAM_CODEC, r -> r.result,
                ByteBufCodecs.optional(itemTagStream()), r -> r.resultTag,
                ByteBufCodecs.VAR_INT, r -> r.ticks,
                CastingRecipe::new);

        @Override
        public MapCodec<CastingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CastingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
