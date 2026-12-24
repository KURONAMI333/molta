package com.kuronami.molta.recipe;

import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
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
import com.kuronami.molta.transfer.MoltaFluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CastingRecipe implements Recipe<CastingRecipeInput> {
    private final TagKey<Fluid> fluid;
    private final int amount;
    private final Ingredient cast;
    private final ItemStack result;
    private final Optional<TagKey<Item>> resultTag;
    private final int ticks;
    private final int resultCount;
    private final List<String> preferredNamespaces;
    private final boolean consumeCast;

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks) {
        this(fluid, amount, cast, result, resultTag, ticks, 1, List.of(), false);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount,
            List<String> preferredNamespaces) {
        this(fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, false);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount,
            List<String> preferredNamespaces, boolean consumeCast) {
        this.fluid = fluid;
        this.amount = Math.max(1, amount);
        this.cast = cast == null ? Ingredient.EMPTY : cast;
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.ticks = Math.max(1, ticks);
        this.resultCount = Math.max(1, resultCount);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.consumeCast = consumeCast;
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result, int ticks) {
        this(fluid, amount, cast, result, Optional.empty(), ticks);
    }

    @Override
    public boolean matches(CastingRecipeInput input, Level level) {
        MoltaFluidStack stack = input.fluid();
        if (stack.isEmpty() || !stack.getFluid().is(fluid) || stack.getAmount() < amount) {
            return false;
        }
        ItemStack castStack = input.cast();
        return !castStack.isEmpty() && cast.test(castStack);
    }

    /** Resolves the concrete result stack; empty when a result tag has no members in this level. */
    public ItemStack resolveResult(Level level) {
        if (level == null) {
            return resultTag.isPresent() ? ItemStack.EMPTY : result.copy();
        }
        return resolveResult(level.registryAccess());
    }

    /** Resolves the concrete result stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveResult(HolderLookup.Provider registries) {
        if (resultTag.isPresent()) {
            if (registries == null) {
                return ItemStack.EMPTY;
            }
            var holderSet = BuiltInRegistries.ITEM.getTag(resultTag.get());
            if (holderSet.isPresent()) {
                List<String> ids = new ArrayList<>();
                List<Item> items = new ArrayList<>();
                for (Holder<Item> holder : holderSet.get()) {
                    holder.unwrapKey().ifPresent(key -> {
                        ids.add(key.location().toString());
                        items.add(holder.value());
                    });
                }
                String chosen = TagOutputResolverLogic.selectPreferred(ids, preferredNamespaces);
                if (chosen != null) {
                    int index = ids.indexOf(chosen);
                    if (index >= 0) {
                        return new ItemStack(items.get(index), resultCount);
                    }
                }
            }
            return ItemStack.EMPTY;
        }
        return result.copy();
    }

    @Override
    public ItemStack assemble(CastingRecipeInput input, HolderLookup.Provider registries) {
        return resolveResult(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return resolveResult(registries);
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

    public int getResultCount() {
        return resultCount;
    }

    public List<String> getPreferredNamespaces() {
        return preferredNamespaces;
    }

    public boolean isConsumeCast() {
        return consumeCast;
    }

    /** Batch cap: coating recipes (consume_cast) are limited by the base stack count. */
    public static int batchLimit(boolean consumeCast, int batch, int castCount) {
        return com.kuronami.molta.logic.MoltenCoatingLogic.batchLimit(consumeCast, batch, castCount);
    }

    private static StreamCodec<RegistryFriendlyByteBuf, List<String>> stringListStream() {
        return StreamCodec.of(
                (buf, list) -> buf.writeCollection(list == null ? List.of() : list,
                        (b, s) -> b.writeUtf(s)),
                buf -> buf.readCollection(ArrayList::new, b -> b.readUtf()));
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
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                Codec.BOOL.optionalFieldOf("consume_cast", false).forGetter(r -> r.consumeCast)
        ).apply(instance, CastingRecipe::new));

        // StreamCodec.composite tops out at six fields here, so encode/decode manually in field order.
        private final StreamCodec<RegistryFriendlyByteBuf, CastingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    AlloyingRecipe.fluidTagStream().encode(buf, r.fluid);
                    ByteBufCodecs.VAR_INT.encode(buf, r.amount);
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.cast);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.BOOL.encode(buf, r.consumeCast);
                },
                buf -> new CastingRecipe(
                        AlloyingRecipe.fluidTagStream().decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.BOOL.decode(buf)));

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
