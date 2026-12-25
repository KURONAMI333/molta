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

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private final Ingredient input;
    private final ItemStack primaryOutput;
    private final Optional<TagKey<Item>> primaryOutputTag;
    private final int primaryOutputCount;
    private final ItemStack bonusPrimaryNugget;
    private final Optional<TagKey<Item>> bonusPrimaryNuggetTag;
    private final int bonusPrimaryNuggetCount;
    private final float bonusPrimaryChance;
    private final ItemStack bonusByproductNugget;
    private final Optional<TagKey<Item>> bonusByproductNuggetTag;
    private final int bonusByproductNuggetCount;
    private final float bonusByproductChance;
    private final int waterMb;
    private final int ticks;
    private final List<String> preferredNamespaces;
    private final float minBar;
    private final float maxBar;

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this(input, primaryOutput, Optional.empty(), 1, bonusPrimaryNugget, Optional.empty(), 1,
                bonusPrimaryChance, bonusByproductNugget, Optional.empty(), 1, bonusByproductChance,
                waterMb, ticks, List.of());
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, 1000, 100);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput,
            Optional<TagKey<Item>> primaryOutputTag, int primaryOutputCount,
            ItemStack bonusPrimaryNugget, Optional<TagKey<Item>> bonusPrimaryNuggetTag, int bonusPrimaryNuggetCount,
            float bonusPrimaryChance,
            ItemStack bonusByproductNugget, Optional<TagKey<Item>> bonusByproductNuggetTag, int bonusByproductNuggetCount,
            float bonusByproductChance, int waterMb, int ticks, List<String> preferredNamespaces) {
        this(input, primaryOutput, primaryOutputTag, primaryOutputCount,
                bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                waterMb, ticks, preferredNamespaces, 0.0F, 0.0F);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput,
            Optional<TagKey<Item>> primaryOutputTag, int primaryOutputCount,
            ItemStack bonusPrimaryNugget, Optional<TagKey<Item>> bonusPrimaryNuggetTag, int bonusPrimaryNuggetCount,
            float bonusPrimaryChance,
            ItemStack bonusByproductNugget, Optional<TagKey<Item>> bonusByproductNuggetTag, int bonusByproductNuggetCount,
            float bonusByproductChance, int waterMb, int ticks, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.primaryOutput = primaryOutput == null ? ItemStack.EMPTY : primaryOutput.copy();
        this.primaryOutputTag = primaryOutputTag == null ? Optional.empty() : primaryOutputTag;
        this.primaryOutputCount = Math.max(1, primaryOutputCount);
        this.bonusPrimaryNugget = bonusPrimaryNugget == null ? ItemStack.EMPTY : bonusPrimaryNugget.copy();
        this.bonusPrimaryNuggetTag = bonusPrimaryNuggetTag == null ? Optional.empty() : bonusPrimaryNuggetTag;
        this.bonusPrimaryNuggetCount = Math.max(1, bonusPrimaryNuggetCount);
        this.bonusPrimaryChance = Math.max(0.0F, Math.min(1.0F, bonusPrimaryChance));
        this.bonusByproductNugget = bonusByproductNugget == null ? ItemStack.EMPTY : bonusByproductNugget.copy();
        this.bonusByproductNuggetTag = bonusByproductNuggetTag == null ? Optional.empty() : bonusByproductNuggetTag;
        this.bonusByproductNuggetCount = Math.max(1, bonusByproductNuggetCount);
        this.bonusByproductChance = Math.max(0.0F, Math.min(1.0F, bonusByproductChance));
        this.waterMb = Math.max(0, waterMb);
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    @Override
    public boolean matches(WashingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete primary output stack; empty when a result tag has no members. */
    public ItemStack resolvePrimary() {
        if (!primaryOutputTag.isPresent()) {
            return primaryOutput.copy();
        }
        return resolveTag(primaryOutputTag.get(), preferredNamespaces, primaryOutputCount);
    }

    /** Resolves the concrete primary output stack via the item registry; empty when the tag has no members. */
    public ItemStack resolvePrimary(HolderLookup.Provider registries) {
        if (!primaryOutputTag.isPresent()) {
            return primaryOutput.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolvePrimary();
    }

    /** Resolves the concrete bonus primary nugget stack; empty when its tag has no members. */
    public ItemStack resolveBonusPrimary() {
        if (!bonusPrimaryNuggetTag.isPresent()) {
            return bonusPrimaryNugget.copy();
        }
        return resolveTag(bonusPrimaryNuggetTag.get(), preferredNamespaces, bonusPrimaryNuggetCount);
    }

    /** Resolves the concrete bonus primary nugget stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveBonusPrimary(HolderLookup.Provider registries) {
        if (!bonusPrimaryNuggetTag.isPresent()) {
            return bonusPrimaryNugget.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveBonusPrimary();
    }

    /** Resolves the concrete bonus byproduct nugget stack; empty when its tag has no members. */
    public ItemStack resolveBonusByproduct() {
        if (!bonusByproductNuggetTag.isPresent()) {
            return bonusByproductNugget.copy();
        }
        return resolveTag(bonusByproductNuggetTag.get(), preferredNamespaces, bonusByproductNuggetCount);
    }

    /** Resolves the concrete bonus byproduct nugget stack via the item registry; empty when its tag has no members. */
    public ItemStack resolveBonusByproduct(HolderLookup.Provider registries) {
        if (!bonusByproductNuggetTag.isPresent()) {
            return bonusByproductNugget.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveBonusByproduct();
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return primaryOutputTag.isPresent() && resolvePrimary().isEmpty();
    }

    @Override
    public ItemStack assemble(WashingRecipeInput input, HolderLookup.Provider registries) {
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
        return ModRecipeSerializers.WASHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.WASHING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public ItemStack getPrimaryOutput() {
        return resolvePrimary();
    }

    public Optional<TagKey<Item>> getPrimaryOutputTag() {
        return primaryOutputTag;
    }

    public int getPrimaryOutputCount() {
        return primaryOutputCount;
    }

    public ItemStack getBonusPrimaryNugget() {
        return resolveBonusPrimary();
    }

    public Optional<TagKey<Item>> getBonusPrimaryNuggetTag() {
        return bonusPrimaryNuggetTag;
    }

    public int getBonusPrimaryNuggetCount() {
        return bonusPrimaryNuggetCount;
    }

    public float getBonusPrimaryChance() {
        return bonusPrimaryChance;
    }

    public ItemStack getBonusByproductNugget() {
        return resolveBonusByproduct();
    }

    public Optional<TagKey<Item>> getBonusByproductNuggetTag() {
        return bonusByproductNuggetTag;
    }

    public int getBonusByproductNuggetCount() {
        return bonusByproductNuggetCount;
    }

    public float getBonusByproductChance() {
        return bonusByproductChance;
    }

    public int getWaterMb() {
        return waterMb;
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

    public float minBar() {
        return minBar;
    }

    public float maxBar() {
        return maxBar;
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

    public static class Serializer implements RecipeSerializer<WashingRecipe> {
        private record PressureWindow(float minBar, float maxBar) {
            private static final MapCodec<PressureWindow> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(PressureWindow::minBar),
                    Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(PressureWindow::maxBar)
            ).apply(instance, PressureWindow::new));
        }

        private final MapCodec<WashingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(r -> r.input),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("primary_output", ItemStack.EMPTY).forGetter(r -> r.primaryOutput),
                TagKey.codec(Registries.ITEM).optionalFieldOf("primary_output_tag").forGetter(r -> r.primaryOutputTag),
                Codec.INT.optionalFieldOf("primary_output_count", 1).forGetter(r -> r.primaryOutputCount),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("bonus_primary_nugget", ItemStack.EMPTY).forGetter(r -> r.bonusPrimaryNugget),
                TagKey.codec(Registries.ITEM).optionalFieldOf("bonus_primary_nugget_tag").forGetter(r -> r.bonusPrimaryNuggetTag),
                Codec.INT.optionalFieldOf("bonus_primary_nugget_count", 1).forGetter(r -> r.bonusPrimaryNuggetCount),
                Codec.FLOAT.optionalFieldOf("bonus_primary_chance", 0.0F).forGetter(r -> r.bonusPrimaryChance),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("bonus_byproduct_nugget", ItemStack.EMPTY).forGetter(r -> r.bonusByproductNugget),
                TagKey.codec(Registries.ITEM).optionalFieldOf("bonus_byproduct_nugget_tag").forGetter(r -> r.bonusByproductNuggetTag),
                Codec.INT.optionalFieldOf("bonus_byproduct_nugget_count", 1).forGetter(r -> r.bonusByproductNuggetCount),
                Codec.FLOAT.optionalFieldOf("bonus_byproduct_chance", 0.0F).forGetter(r -> r.bonusByproductChance),
                Codec.INT.optionalFieldOf("water_mb", 1000).forGetter(r -> r.waterMb),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(r -> r.ticks),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                PressureWindow.CODEC.forGetter(r -> new PressureWindow(r.minBar, r.maxBar))
        ).apply(instance, (input, primaryOutput, primaryOutputTag, primaryOutputCount,
                bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                waterMb, ticks, preferredNamespaces, pressure) -> new WashingRecipe(
                        input, primaryOutput, primaryOutputTag, primaryOutputCount,
                        bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                        bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                        waterMb, ticks, preferredNamespaces, pressure.minBar(), pressure.maxBar())));

        // StreamCodec.composite tops out at six fields here, so encode/decode manually in field order.
        private final StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.primaryOutput);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.primaryOutputTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.primaryOutputCount);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.bonusPrimaryNugget);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.bonusPrimaryNuggetTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.bonusPrimaryNuggetCount);
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusPrimaryChance);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.bonusByproductNugget);
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.bonusByproductNuggetTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.bonusByproductNuggetCount);
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusByproductChance);
                    ByteBufCodecs.VAR_INT.encode(buf, r.waterMb);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new WashingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        @Override
        public MapCodec<WashingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
