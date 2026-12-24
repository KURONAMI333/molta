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

public class SawingRecipe implements Recipe<SawingRecipeInput> {
    private final @Nullable Ingredient input;
    private final @Nullable ItemStackTemplate output;
    private final @Nullable ItemStackTemplate secondaryOutput;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final Optional<TagKey<Item>> byproductTag;
    private final int byproductCount;
    private final float secondaryChance;
    private final int ticks;
    private final List<String> preferredNamespaces;

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, toTemplate(output), toTemplate(secondaryOutput), Optional.empty(), 1,
                Optional.empty(), 1, secondaryChance, ticks, List.of());
    }

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput, float secondaryChance) {
        this(input, output, secondaryOutput, secondaryChance, 40);
    }

    private SawingRecipe(@Nullable Ingredient input, @Nullable ItemStackTemplate output,
            @Nullable ItemStackTemplate secondaryOutput, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> byproductTag, int byproductCount, float secondaryChance, int ticks,
            List<String> preferredNamespaces) {
        this.input = input;
        this.output = output;
        this.secondaryOutput = secondaryOutput;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.byproductTag = byproductTag == null ? Optional.empty() : byproductTag;
        this.byproductCount = Math.max(1, byproductCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(SawingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || this.input == null || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete output stack; empty when a result tag has no members. */
    public ItemStack resolveResult() {
        if (resultTag.isPresent()) {
            return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
        }
        return materialize(output);
    }

    /** Resolves the concrete secondary output stack; empty when a byproduct tag has no members. */
    public ItemStack resolveSecondary() {
        if (byproductTag.isPresent()) {
            return resolveTag(byproductTag.get(), preferredNamespaces, byproductCount);
        }
        return materialize(secondaryOutput);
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
    public ItemStack assemble(SawingRecipeInput input) {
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
    public RecipeSerializer<? extends Recipe<SawingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.SAWING.get();
    }

    @Override
    public RecipeType<? extends Recipe<SawingRecipeInput>> getType() {
        return ModRecipeTypes.SAWING.get();
    }

    @Nullable
    public Ingredient getInput() {
        return input;
    }

    public ItemStack getOutput() {
        return resolveResult();
    }

    public Optional<TagKey<Item>> getResultTag() {
        return resultTag;
    }

    public int getResultCount() {
        return resultCount;
    }

    public ItemStack getSecondaryOutput() {
        return resolveSecondary();
    }

    public Optional<TagKey<Item>> getByproductTag() {
        return byproductTag;
    }

    public int getByproductCount() {
        return byproductCount;
    }

    public float getSecondaryChance() {
        return secondaryChance;
    }

    public int getTicks() {
        return ticks;
    }

    public List<String> getPreferredNamespaces() {
        return preferredNamespaces;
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

        public static final MapCodec<SawingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                ItemStackTemplate.CODEC.optionalFieldOf("output").forGetter(r -> Optional.ofNullable(r.output)),
                ItemStackTemplate.CODEC.optionalFieldOf("secondary_output")
                        .forGetter(r -> Optional.ofNullable(r.secondaryOutput)),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(r -> r.secondaryChance),
                Codec.INT.optionalFieldOf("ticks", 40).forGetter(r -> r.ticks),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                TagKey.codec(Registries.ITEM).optionalFieldOf("byproduct_tag").forGetter(r -> r.byproductTag),
                Codec.INT.optionalFieldOf("byproduct_count", 1).forGetter(r -> r.byproductCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces)
        ).apply(instance, (input, output, secondaryOutput, secondaryChance, ticks,
                resultTag, resultCount, byproductTag, byproductCount, preferredNamespaces) ->
                new SawingRecipe(input, output.orElse(null), secondaryOutput.orElse(null),
                        resultTag, resultCount, byproductTag, byproductCount, secondaryChance, ticks,
                        preferredNamespaces)));

        // StreamCodec.composite tops out at six fields in some targets, so encode/decode manually in field order.
        public static final StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.output));
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.secondaryOutput));
                    ByteBufCodecs.FLOAT.encode(buf, r.secondaryChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.byproductTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.byproductCount);
                    stringListStream().encode(buf, r.preferredNamespaces);
                },
                buf -> {
                    Ingredient input = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
                    ItemStackTemplate output = OPTIONAL_STACK_STREAM.decode(buf).orElse(null);
                    ItemStackTemplate secondaryOutput = OPTIONAL_STACK_STREAM.decode(buf).orElse(null);
                    float secondaryChance = ByteBufCodecs.FLOAT.decode(buf);
                    int ticks = ByteBufCodecs.VAR_INT.decode(buf);
                    Optional<TagKey<Item>> resultTag = ByteBufCodecs.optional(itemTagStream()).decode(buf);
                    int resultCount = ByteBufCodecs.VAR_INT.decode(buf);
                    Optional<TagKey<Item>> byproductTag = ByteBufCodecs.optional(itemTagStream()).decode(buf);
                    int byproductCount = ByteBufCodecs.VAR_INT.decode(buf);
                    List<String> preferredNamespaces = stringListStream().decode(buf);
                    return new SawingRecipe(input, output, secondaryOutput, resultTag, resultCount,
                            byproductTag, byproductCount, secondaryChance, ticks, preferredNamespaces);
                });

        public static RecipeSerializer<SawingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
