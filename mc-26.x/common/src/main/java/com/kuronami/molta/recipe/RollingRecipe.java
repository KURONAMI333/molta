package com.kuronami.molta.recipe;

import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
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

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RollingRecipe implements Recipe<RollingRecipeInput> {
    private final @Nullable Ingredient input;
    private final int inputCount;
    private final @Nullable ItemStackTemplate result;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final int ticks;
    private final List<String> preferredNamespaces;
    private final float minBar;
    private final float maxBar;

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result, int ticks) {
        this(input, inputCount, toTemplate(result), Optional.empty(), 1, ticks, List.of(), 0.0F, 0.0F);
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result) {
        this(input, inputCount, result, 60);
    }

    private RollingRecipe(@Nullable Ingredient input, int inputCount, @Nullable ItemStackTemplate result,
            Optional<TagKey<Item>> resultTag, int resultCount, int ticks, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.result = result;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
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
    public boolean matches(RollingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || stack.getCount() < inputCount
                || this.input == null || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete result stack; empty when a result tag has no members. */
    public ItemStack resolveResult() {
        if (resultTag.isPresent()) {
            return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
        }
        return materialize(result);
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    private static ItemStack resolveTag(TagKey<Item> tag, List<String> preferredNamespaces, int count) {
        List<String> ids = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            holder.unwrapKey().ifPresent(key -> {
                ids.add(key.identifier().toString());
                items.add(holder.value());
            });
        }
        String chosen = TagOutputResolverLogic.selectPreferred(ids, preferredNamespaces);
        if (chosen != null) {
            int index = ids.indexOf(chosen);
            if (index >= 0) {
                return new ItemStack(items.get(index), Math.max(1, count));
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack assemble(RollingRecipeInput input) {
        return resolveResult();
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
    public RecipeSerializer<? extends Recipe<RollingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.ROLLING.get();
    }

    @Override
    public RecipeType<? extends Recipe<RollingRecipeInput>> getType() {
        return ModRecipeTypes.ROLLING.get();
    }

    @Nullable
    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public ItemStack getResult() {
        return resolveResult();
    }

    public Optional<TagKey<Item>> getResultTag() {
        return resultTag;
    }

    public int getResultCount() {
        return resultCount;
    }

    public List<String> getPreferredNamespaces() {
        return preferredNamespaces;
    }

    public int getTicks() {
        return ticks;
    }

    public float minBar() {
        return minBar;
    }

    public float maxBar() {
        return maxBar;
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

        public static final MapCodec<RollingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                Codec.INT.optionalFieldOf("input_count", 1).forGetter(r -> r.inputCount),
                ItemStackTemplate.CODEC.optionalFieldOf("result").forGetter(r -> Optional.ofNullable(r.result)),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(r -> r.ticks),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, (input, inputCount, result, resultTag, resultCount, ticks, preferredNamespaces, minBar, maxBar) ->
                new RollingRecipe(input, inputCount, result.orElse(null), resultTag, resultCount, ticks,
                        preferredNamespaces, minBar, maxBar)));

        // StreamCodec.composite tops out at six fields in some targets, so encode/decode manually in field order.
        public static final StreamCodec<RegistryFriendlyByteBuf, RollingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ByteBufCodecs.VAR_INT.encode(buf, r.inputCount);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.result));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new RollingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        public static RecipeSerializer<RollingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
