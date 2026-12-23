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

public class SawingRecipe implements Recipe<SawingRecipeInput> {
    private final Ingredient input;
    private final ItemStack output;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final ItemStack secondaryOutput;
    private final Optional<TagKey<Item>> byproductTag;
    private final int byproductCount;
    private final float secondaryChance;
    private final int ticks;
    private final List<String> preferredNamespaces;

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(input, output, secondaryOutput, secondaryChance, ticks,
                Optional.empty(), 1, Optional.empty(), 1, List.of());
    }

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput, float secondaryChance) {
        this(input, output, secondaryOutput, secondaryChance, 40);
    }

    public SawingRecipe(Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> byproductTag, int byproductCount, List<String> preferredNamespaces) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.output = output == null ? ItemStack.EMPTY : output.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.secondaryOutput = secondaryOutput == null ? ItemStack.EMPTY : secondaryOutput.copy();
        this.byproductTag = byproductTag == null ? Optional.empty() : byproductTag;
        this.byproductCount = Math.max(1, byproductCount);
        this.secondaryChance = Math.max(0.0F, Math.min(1.0F, secondaryChance));
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
    }

    @Override
    public boolean matches(SawingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete output stack; empty when a result tag has no members. */
    public ItemStack resolveResult() {
        if (!resultTag.isPresent()) {
            return output.copy();
        }
        return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
    }

    /** Resolves the concrete output stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveResult(HolderLookup.Provider registries) {
        if (!resultTag.isPresent()) {
            return output.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveResult();
    }

    /** Resolves the concrete secondary output stack; empty when a byproduct tag has no members. */
    public ItemStack resolveSecondary() {
        if (!byproductTag.isPresent()) {
            return secondaryOutput.copy();
        }
        return resolveTag(byproductTag.get(), preferredNamespaces, byproductCount);
    }

    /** Resolves the concrete secondary output stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveSecondary(HolderLookup.Provider registries) {
        if (!byproductTag.isPresent()) {
            return secondaryOutput.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveSecondary();
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    @Override
    public ItemStack assemble(SawingRecipeInput input, HolderLookup.Provider registries) {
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
        list.add(input);
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SAWING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.SAWING.get();
    }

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

    public static class Serializer implements RecipeSerializer<SawingRecipe> {
        private final MapCodec<SawingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("output", ItemStack.EMPTY).forGetter(r -> r.output),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("secondary_output", ItemStack.EMPTY).forGetter(r -> r.secondaryOutput),
                Codec.FLOAT.optionalFieldOf("secondary_chance", 0.0F).forGetter(r -> r.secondaryChance),
                Codec.INT.optionalFieldOf("ticks", 40).forGetter(r -> r.ticks),
                TagKey.codec(Registries.ITEM).optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                TagKey.codec(Registries.ITEM).optionalFieldOf("byproduct_tag").forGetter(r -> r.byproductTag),
                Codec.INT.optionalFieldOf("byproduct_count", 1).forGetter(r -> r.byproductCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces)
        ).apply(instance, SawingRecipe::new));

        // StreamCodec.composite tops out at six fields here, so encode/decode manually in field order.
        private final StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.output);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.secondaryOutput);
                    ByteBufCodecs.FLOAT.encode(buf, r.secondaryChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.byproductTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.byproductCount);
                    stringListStream().encode(buf, r.preferredNamespaces);
                },
                buf -> new SawingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf)));

        @Override
        public MapCodec<SawingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SawingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
