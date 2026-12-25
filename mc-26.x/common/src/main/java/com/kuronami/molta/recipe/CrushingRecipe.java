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

public class CrushingRecipe implements Recipe<CrushingRecipeInput> {
    private final @Nullable Ingredient input;
    private final @Nullable ItemStackTemplate primaryOutput;
    private final @Nullable ItemStackTemplate secondaryOutput;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final Optional<TagKey<Item>> secondaryTag;
    private final int secondaryCount;
    private final float secondaryChance;
    private final int ticks;
    private final List<String> preferredNamespaces;
    private final float minBar;
    private final float maxBar;

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, toTemplate(primaryOutput), toTemplate(secondaryOutput), Optional.empty(), 1,
                Optional.empty(), 1, secondaryChance, ticks, List.of(), 0.0F, 0.0F);
    }

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput, float secondaryChance) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, 100);
    }

    private CrushingRecipe(@Nullable Ingredient input, @Nullable ItemStackTemplate primaryOutput,
            @Nullable ItemStackTemplate secondaryOutput, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> secondaryTag, int secondaryCount, float secondaryChance, int ticks,
            List<String> preferredNamespaces, float minBar, float maxBar) {
        this.input = input;
        this.primaryOutput = primaryOutput;
        this.secondaryOutput = secondaryOutput;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.secondaryTag = secondaryTag == null ? Optional.empty() : secondaryTag;
        this.secondaryCount = Math.max(1, secondaryCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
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
    public boolean matches(CrushingRecipeInput input, Level level) {
        if (!hasUnresolvedOutput()) {
            ItemStack stack = input.item();
            return !stack.isEmpty() && this.input != null && this.input.test(stack);
        }
        return false;
    }

    /** Resolves the concrete primary output stack; empty when a result tag has no members. */
    public ItemStack resolvePrimary() {
        if (resultTag.isPresent()) {
            return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
        }
        return materialize(primaryOutput);
    }

    /** Resolves the concrete secondary output stack; empty when a secondary tag has no members. */
    public ItemStack resolveSecondary() {
        if (secondaryTag.isPresent()) {
            return resolveTag(secondaryTag.get(), preferredNamespaces, secondaryCount);
        }
        return materialize(secondaryOutput);
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolvePrimary().isEmpty();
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
    public ItemStack assemble(CrushingRecipeInput input) {
        return resolvePrimary();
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
    public RecipeSerializer<? extends Recipe<CrushingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.CRUSHING.get();
    }

    @Override
    public RecipeType<? extends Recipe<CrushingRecipeInput>> getType() {
        return ModRecipeTypes.CRUSHING.get();
    }

    @Nullable
    public Ingredient getInput() {
        return input;
    }

    public ItemStack getPrimaryOutput() {
        return resolvePrimary();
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

    public Optional<TagKey<Item>> getSecondaryTag() {
        return secondaryTag;
    }

    public int getSecondaryCount() {
        return secondaryCount;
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

        public static final MapCodec<CrushingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                ItemStackTemplate.CODEC.optionalFieldOf("primary_output")
                        .forGetter(r -> Optional.ofNullable(r.primaryOutput)),
                ItemStackTemplate.CODEC.optionalFieldOf("secondary_output")
                        .forGetter(r -> Optional.ofNullable(r.secondaryOutput)),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(r -> r.secondaryChance),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(r -> r.ticks),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                TagKey.codec(Registries.ITEM).optionalFieldOf("secondary_tag").forGetter(r -> r.secondaryTag),
                Codec.INT.optionalFieldOf("secondary_count", 1).forGetter(r -> r.secondaryCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, (input, primaryOutput, secondaryOutput, secondaryChance, ticks,
                resultTag, resultCount, secondaryTag, secondaryCount, preferredNamespaces, minBar, maxBar) ->
                new CrushingRecipe(input, primaryOutput.orElse(null), secondaryOutput.orElse(null),
                        resultTag, resultCount, secondaryTag, secondaryCount, secondaryChance, ticks,
                        preferredNamespaces, minBar, maxBar)));

        // StreamCodec.composite tops out at six fields in some targets, so encode/decode manually in field order.
        public static final StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.primaryOutput));
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.secondaryOutput));
                    ByteBufCodecs.FLOAT.encode(buf, r.secondaryChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.secondaryTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.secondaryCount);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> {
                    Ingredient input = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
                    ItemStackTemplate primaryOutput = OPTIONAL_STACK_STREAM.decode(buf).orElse(null);
                    ItemStackTemplate secondaryOutput = OPTIONAL_STACK_STREAM.decode(buf).orElse(null);
                    float secondaryChance = ByteBufCodecs.FLOAT.decode(buf);
                    int ticks = ByteBufCodecs.VAR_INT.decode(buf);
                    Optional<TagKey<Item>> resultTag = ByteBufCodecs.optional(itemTagStream()).decode(buf);
                    int resultCount = ByteBufCodecs.VAR_INT.decode(buf);
                    Optional<TagKey<Item>> secondaryTag = ByteBufCodecs.optional(itemTagStream()).decode(buf);
                    int secondaryCount = ByteBufCodecs.VAR_INT.decode(buf);
                    List<String> preferredNamespaces = stringListStream().decode(buf);
                    float minBar = ByteBufCodecs.FLOAT.decode(buf);
                    float maxBar = ByteBufCodecs.FLOAT.decode(buf);
                    return new CrushingRecipe(input, primaryOutput, secondaryOutput, resultTag, resultCount,
                            secondaryTag, secondaryCount, secondaryChance, ticks, preferredNamespaces, minBar, maxBar);
                });

        public static RecipeSerializer<CrushingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
