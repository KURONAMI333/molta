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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CrushingRecipe implements Recipe<CrushingRecipeInput> {
    private final Ingredient input;
    private final ItemStack primaryOutput;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final ItemStack secondaryOutput;
    private final Optional<TagKey<Item>> secondaryTag;
    private final int secondaryCount;
    private final float secondaryChance;
    private final int ticks;
    private final List<String> preferredNamespaces;
    private final float minBar;
    private final float maxBar;

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, ticks,
                Optional.empty(), 1, Optional.empty(), 1, List.of());
    }

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput, float secondaryChance) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, 100);
    }

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> secondaryTag, int secondaryCount, List<String> preferredNamespaces) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, ticks, resultTag, resultCount,
                secondaryTag, secondaryCount, preferredNamespaces, 0.0F, 0.0F);
    }

    public CrushingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> secondaryTag, int secondaryCount, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.primaryOutput = primaryOutput == null ? ItemStack.EMPTY : primaryOutput.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.secondaryOutput = secondaryOutput == null ? ItemStack.EMPTY : secondaryOutput.copy();
        this.secondaryTag = secondaryTag == null ? Optional.empty() : secondaryTag;
        this.secondaryCount = Math.max(1, secondaryCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    @Override
    public boolean matches(CrushingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete primary output stack; empty when a result tag has no members. */
    public ItemStack resolvePrimary() {
        if (!resultTag.isPresent()) {
            return primaryOutput.copy();
        }
        return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
    }

    /** Resolves the concrete primary output stack via the item registry; empty when the tag has no members. */
    public ItemStack resolvePrimary(HolderLookup.Provider registries) {
        if (!resultTag.isPresent()) {
            return primaryOutput.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolvePrimary();
    }

    /** Resolves the concrete secondary output stack; empty when a secondary tag has no members. */
    public ItemStack resolveSecondary() {
        if (!secondaryTag.isPresent()) {
            return secondaryOutput.copy();
        }
        return resolveTag(secondaryTag.get(), preferredNamespaces, secondaryCount);
    }

    /** Resolves the concrete secondary output stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveSecondary(HolderLookup.Provider registries) {
        if (!secondaryTag.isPresent()) {
            return secondaryOutput.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveSecondary();
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolvePrimary().isEmpty();
    }

    @Override
    public ItemStack assemble(CrushingRecipeInput input, HolderLookup.Provider registries) {
        return resolvePrimary(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return resolvePrimary(registries);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CRUSHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.CRUSHING.get();
    }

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

    private static ItemStack resolveTag(TagKey<Item> tag, List<String> preferredNamespaces, int count) {
        var holderSet = BuiltInRegistries.ITEM.getTag(tag);
        if (holderSet.isEmpty()) {
            return ItemStack.EMPTY;
        }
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
                return new ItemStack(items.get(index), Math.max(1, count));
            }
        }
        return ItemStack.EMPTY;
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

    public static class Serializer implements RecipeSerializer<CrushingRecipe> {
        private final MapCodec<CrushingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("primary_output", ItemStack.EMPTY).forGetter(r -> r.primaryOutput),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("secondary_output", ItemStack.EMPTY).forGetter(r -> r.secondaryOutput),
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
        ).apply(instance, CrushingRecipe::new));

        // StreamCodec.composite tops out at six fields here, so encode/decode manually in field order.
        private final StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.primaryOutput);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.secondaryOutput);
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
                buf -> new CrushingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        @Override
        public MapCodec<CrushingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
