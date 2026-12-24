package com.kuronami.molta.recipe;

import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CastingRecipe implements Recipe<CastingRecipeInput> {
    private final TagKey<Fluid> fluid;
    private final int amount;
    private final @Nullable Ingredient cast;
    private final @Nullable ItemStackTemplate result;
    private final Optional<TagKey<Item>> resultTag;
    private final int ticks;
    private final int resultCount;
    private final List<String> preferredNamespaces;
    private final boolean consumeCast;

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks) {
        this(fluid, amount, cast, toTemplate(result), resultTag, ticks, 1, List.of(), false);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount,
            List<String> preferredNamespaces) {
        this(fluid, amount, cast, toTemplate(result), resultTag, ticks, resultCount, preferredNamespaces, false);
    }

    private CastingRecipe(TagKey<Fluid> fluid, int amount, @Nullable Ingredient cast,
            @Nullable ItemStackTemplate result, Optional<TagKey<Item>> resultTag, int ticks,
            int resultCount, List<String> preferredNamespaces, boolean consumeCast) {
        this.fluid = fluid;
        this.amount = Math.max(1, amount);
        this.cast = cast;
        this.result = result;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.ticks = Math.max(1, ticks);
        this.resultCount = Math.max(1, resultCount);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.consumeCast = consumeCast;
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result, int ticks) {
        this(fluid, amount, cast, result, Optional.empty(), ticks);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(CastingRecipeInput input, Level level) {
        MoltaFluidStack stack = input.fluid();
        if (stack.isEmpty() || !stack.is(fluid) || stack.getAmount() < amount) {
            return false;
        }
        ItemStack castStack = input.cast();
        return !castStack.isEmpty() && cast != null && cast.test(castStack);
    }

    /** Resolves the concrete result stack; empty when a result tag has no members in this level. */
    public ItemStack resolveResult(Level level) {
        if (level == null && resultTag.isPresent()) {
            return ItemStack.EMPTY;
        }
        return resolveResultInternal();
    }

    /** Resolves the concrete result stack without requiring a level or registry provider. */
    public ItemStack resolveResult() {
        return resolveResultInternal();
    }

    /**
     * Resolves the concrete result stack via the item registry; empty when the tag has no members.
     * Kept for callers that still pass a registry provider after the 26.x recipe API change.
     */
    public ItemStack resolveResult(HolderLookup.Provider registries) {
        if (registries == null && resultTag.isPresent()) {
            return ItemStack.EMPTY;
        }
        return resolveResultInternal();
    }

    private ItemStack resolveResultInternal() {
        if (resultTag.isPresent()) {
            List<String> ids = new ArrayList<>();
            List<Item> items = new ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(resultTag.get())) {
                holder.unwrapKey().ifPresent(key -> {
                    ids.add(key.identifier().toString());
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
            return ItemStack.EMPTY;
        }
        return materialize(result);
    }

    @Override
    public ItemStack assemble(CastingRecipeInput input) {
        return resolveResultInternal();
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
        if (cast != null) {
            list.add(cast);
        }
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<CastingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.CASTING.get();
    }

    @Override
    public RecipeType<? extends Recipe<CastingRecipeInput>> getType() {
        return ModRecipeTypes.CASTING.get();
    }

    public TagKey<Fluid> getFluid() {
        return fluid;
    }

    public int getAmount() {
        return amount;
    }

    @Nullable
    public Ingredient getCast() {
        return cast;
    }

    public ItemStack getResult() {
        return materialize(result);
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

    /** True when the coating consumes one item from the cast slot per result. */
    public boolean isConsumeCast() {
        return consumeCast;
    }

    private static StreamCodec<RegistryFriendlyByteBuf, List<String>> stringListStream() {
        return StreamCodec.of(
                (buf, list) -> {
                    if (list == null) {
                        buf.writeVarInt(0);
                        return;
                    }
                    buf.writeVarInt(list.size());
                    for (String s : list) {
                        buf.writeUtf(s);
                    }
                },
                buf -> {
                    int size = buf.readVarInt();
                    List<String> out = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        out.add(buf.readUtf());
                    }
                    return out;
                });
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TagKey<Item>> itemTagStream() {
        return StreamCodec.of(
                (buf, tag) -> buf.writeIdentifier(tag.location()),
                buf -> TagKey.create(Registries.ITEM, buf.readIdentifier()));
    }

    public static final class Serializer {
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_STACK_STREAM =
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

        public static final MapCodec<CastingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TagKey.codec(Registries.FLUID).fieldOf("fluid").forGetter(r -> r.fluid),
                Codec.INT.fieldOf("amount").forGetter(r -> r.amount),
                Ingredient.CODEC.fieldOf("cast").forGetter(r -> r.cast),
                ItemStackTemplate.CODEC.optionalFieldOf("result").forGetter(r -> Optional.ofNullable(r.result)),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                Codec.BOOL.optionalFieldOf("consume_cast", false).forGetter(r -> r.consumeCast)
        ).apply(instance, (fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, consumeCast) ->
                new CastingRecipe(fluid, amount, cast, result.orElse(null), resultTag, ticks,
                        resultCount, preferredNamespaces, consumeCast)));

        // StreamCodec.composite tops out at six fields in some targets, so encode/decode manually in field order.
        public static final StreamCodec<RegistryFriendlyByteBuf, CastingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    AlloyingRecipe.fluidTagStream().encode(buf, r.fluid);
                    ByteBufCodecs.VAR_INT.encode(buf, r.amount);
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.cast);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.result));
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
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.BOOL.decode(buf)));

        public static RecipeSerializer<CastingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
