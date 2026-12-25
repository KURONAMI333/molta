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

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private final @Nullable Ingredient input;
    private final @Nullable ItemStackTemplate primaryOutput;
    private final Optional<TagKey<Item>> primaryOutputTag;
    private final int primaryOutputCount;
    private final @Nullable ItemStackTemplate bonusPrimaryNugget;
    private final Optional<TagKey<Item>> bonusPrimaryNuggetTag;
    private final int bonusPrimaryNuggetCount;
    private final float bonusPrimaryChance;
    private final @Nullable ItemStackTemplate bonusByproductNugget;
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
        this(input, toTemplate(primaryOutput), Optional.empty(), 1,
                toTemplate(bonusPrimaryNugget), Optional.empty(), 1, bonusPrimaryChance,
                toTemplate(bonusByproductNugget), Optional.empty(), 1, bonusByproductChance,
                waterMb, ticks, List.of(), 0.0F, 0.0F);
    }

    private WashingRecipe(@Nullable Ingredient input, @Nullable ItemStackTemplate primaryOutput,
            Optional<TagKey<Item>> primaryOutputTag, int primaryOutputCount,
            @Nullable ItemStackTemplate bonusPrimaryNugget, Optional<TagKey<Item>> bonusPrimaryNuggetTag,
            int bonusPrimaryNuggetCount, float bonusPrimaryChance,
            @Nullable ItemStackTemplate bonusByproductNugget, Optional<TagKey<Item>> bonusByproductNuggetTag,
            int bonusByproductNuggetCount, float bonusByproductChance,
            int waterMb, int ticks, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this.input = input;
        this.primaryOutput = primaryOutput;
        this.primaryOutputTag = primaryOutputTag == null ? Optional.empty() : primaryOutputTag;
        this.primaryOutputCount = Math.max(1, primaryOutputCount);
        this.bonusPrimaryNugget = bonusPrimaryNugget;
        this.bonusPrimaryNuggetTag = bonusPrimaryNuggetTag == null ? Optional.empty() : bonusPrimaryNuggetTag;
        this.bonusPrimaryNuggetCount = Math.max(1, bonusPrimaryNuggetCount);
        this.bonusPrimaryChance = Math.max(0.0F, Math.min(1.0F, bonusPrimaryChance));
        this.bonusByproductNugget = bonusByproductNugget;
        this.bonusByproductNuggetTag = bonusByproductNuggetTag == null ? Optional.empty() : bonusByproductNuggetTag;
        this.bonusByproductNuggetCount = Math.max(1, bonusByproductNuggetCount);
        this.bonusByproductChance = Math.max(0.0F, Math.min(1.0F, bonusByproductChance));
        this.waterMb = Math.max(0, waterMb);
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, 1000, 100);
    }

    @Nullable
    private static ItemStackTemplate toTemplate(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : ItemStackTemplate.fromNonEmptyStack(stack);
    }

    private static ItemStack materialize(@Nullable ItemStackTemplate template) {
        return template == null ? ItemStack.EMPTY : template.create();
    }

    @Override
    public boolean matches(WashingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || this.input == null || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete primary output stack; empty when a result tag has no members. */
    public ItemStack resolvePrimary() {
        if (primaryOutputTag.isPresent()) {
            return resolveTag(primaryOutputTag.get(), preferredNamespaces, primaryOutputCount);
        }
        return materialize(primaryOutput);
    }

    /** Resolves the concrete bonus primary nugget stack; empty when its tag has no members. */
    public ItemStack resolveBonusPrimary() {
        if (bonusPrimaryNuggetTag.isPresent()) {
            return resolveTag(bonusPrimaryNuggetTag.get(), preferredNamespaces, bonusPrimaryNuggetCount);
        }
        return materialize(bonusPrimaryNugget);
    }

    /** Resolves the concrete bonus byproduct nugget stack; empty when its tag has no members. */
    public ItemStack resolveBonusByproduct() {
        if (bonusByproductNuggetTag.isPresent()) {
            return resolveTag(bonusByproductNuggetTag.get(), preferredNamespaces, bonusByproductNuggetCount);
        }
        return materialize(bonusByproductNugget);
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return primaryOutputTag.isPresent() && resolvePrimary().isEmpty();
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
    public ItemStack assemble(WashingRecipeInput input) {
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
    public RecipeSerializer<? extends Recipe<WashingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.WASHING.get();
    }

    @Override
    public RecipeType<? extends Recipe<WashingRecipeInput>> getType() {
        return ModRecipeTypes.WASHING.get();
    }

    @Nullable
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

        private record PressureWindow(float minBar, float maxBar) {
            private static final MapCodec<PressureWindow> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(PressureWindow::minBar),
                    Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(PressureWindow::maxBar)
            ).apply(instance, PressureWindow::new));
        }

        public static final MapCodec<WashingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("input").forGetter(r -> r.input),
                ItemStackTemplate.CODEC.optionalFieldOf("primary_output")
                        .forGetter(r -> Optional.ofNullable(r.primaryOutput)),
                TagKey.codec(Registries.ITEM).optionalFieldOf("primary_output_tag")
                        .forGetter(r -> r.primaryOutputTag),
                Codec.INT.optionalFieldOf("primary_output_count", 1).forGetter(r -> r.primaryOutputCount),
                ItemStackTemplate.CODEC.optionalFieldOf("bonus_primary_nugget")
                        .forGetter(r -> Optional.ofNullable(r.bonusPrimaryNugget)),
                TagKey.codec(Registries.ITEM).optionalFieldOf("bonus_primary_nugget_tag")
                        .forGetter(r -> r.bonusPrimaryNuggetTag),
                Codec.INT.optionalFieldOf("bonus_primary_nugget_count", 1)
                        .forGetter(r -> r.bonusPrimaryNuggetCount),
                Codec.FLOAT.optionalFieldOf("bonus_primary_chance", 0.0F).forGetter(r -> r.bonusPrimaryChance),
                ItemStackTemplate.CODEC.optionalFieldOf("bonus_byproduct_nugget")
                        .forGetter(r -> Optional.ofNullable(r.bonusByproductNugget)),
                TagKey.codec(Registries.ITEM).optionalFieldOf("bonus_byproduct_nugget_tag")
                        .forGetter(r -> r.bonusByproductNuggetTag),
                Codec.INT.optionalFieldOf("bonus_byproduct_nugget_count", 1)
                        .forGetter(r -> r.bonusByproductNuggetCount),
                Codec.FLOAT.optionalFieldOf("bonus_byproduct_chance", 0.0F).forGetter(r -> r.bonusByproductChance),
                Codec.INT.optionalFieldOf("water_mb", 1000).forGetter(r -> r.waterMb),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(r -> r.ticks),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                PressureWindow.CODEC.forGetter(r -> new PressureWindow(r.minBar, r.maxBar))
        ).apply(instance, (input, primaryOutput, primaryOutputTag, primaryOutputCount,
                bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                waterMb, ticks, preferredNamespaces, pressure) ->
                new WashingRecipe(input, primaryOutput.orElse(null), primaryOutputTag, primaryOutputCount,
                        bonusPrimaryNugget.orElse(null), bonusPrimaryNuggetTag, bonusPrimaryNuggetCount,
                        bonusPrimaryChance,
                        bonusByproductNugget.orElse(null), bonusByproductNuggetTag, bonusByproductNuggetCount,
                        bonusByproductChance, waterMb, ticks, preferredNamespaces,
                        pressure.minBar(), pressure.maxBar())));

        // StreamCodec.composite tops out at six fields in some targets, so encode/decode manually in field order.
        public static final StreamCodec<RegistryFriendlyByteBuf, WashingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.input);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.primaryOutput));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.primaryOutputTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.primaryOutputCount);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.bonusPrimaryNugget));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.bonusPrimaryNuggetTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.bonusPrimaryNuggetCount);
                    ByteBufCodecs.FLOAT.encode(buf, r.bonusPrimaryChance);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.bonusByproductNugget));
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
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        public static RecipeSerializer<WashingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
