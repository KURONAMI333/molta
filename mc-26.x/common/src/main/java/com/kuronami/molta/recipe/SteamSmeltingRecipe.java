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

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private final @Nullable Ingredient primaryIngredient;
    private final int primaryCount;
    private final @Nullable Ingredient secondaryIngredient;
    private final int secondaryCount;
    private final @Nullable ItemStackTemplate result;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final List<String> preferredNamespaces;
    private final int ticks;
    private final float minBar;
    private final float maxBar;

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, toTemplate(result),
                Optional.empty(), 1, List.of(), ticks, 0.0F, 0.0F);
    }

    private SteamSmeltingRecipe(@Nullable Ingredient primaryIngredient, int primaryCount,
            @Nullable Ingredient secondaryIngredient, int secondaryCount,
            @Nullable ItemStackTemplate result, Optional<TagKey<Item>> resultTag, int resultCount,
            List<String> preferredNamespaces, int ticks, float minBar, float maxBar) {
        this.primaryIngredient = primaryIngredient;
        this.primaryCount = Math.max(1, primaryCount);
        this.secondaryIngredient = secondaryIngredient;
        this.secondaryCount = Math.max(0, secondaryCount);
        this.result = result;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.ticks = Math.max(1, ticks);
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
    public boolean matches(SteamSmeltingRecipeInput input, Level level) {
        ItemStack primary = input.primary();
        if (primary.isEmpty() || primary.getCount() < primaryCount
                || primaryIngredient == null || !primaryIngredient.test(primary)) {
            return false;
        }
        if (secondaryCount > 0) {
            ItemStack secondary = input.secondary();
            if (secondary.isEmpty() || secondary.getCount() < secondaryCount
                    || secondaryIngredient == null || !secondaryIngredient.test(secondary)) {
                return false;
            }
        }
        return !hasUnresolvedOutput();
    }

    public ItemStack resolveResult() {
        if (resultTag.isEmpty()) {
            return materialize(result);
        }
        List<String> ids = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(resultTag.get())) {
            holder.unwrapKey().ifPresent(k -> {
                ids.add(k.identifier().toString());
                items.add(holder.value());
            });
        }
        String picked = TagOutputResolverLogic.selectPreferred(ids, preferredNamespaces);
        if (picked != null) {
            int index = ids.indexOf(picked);
            if (index >= 0) {
                return new ItemStack(items.get(index), resultCount);
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input) {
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
        if (primaryIngredient != null) {
            list.add(primaryIngredient);
        }
        if (secondaryCount > 0 && secondaryIngredient != null) {
            list.add(secondaryIngredient);
        }
        return list;
    }

    @Override
    public RecipeSerializer<? extends Recipe<SteamSmeltingRecipeInput>> getSerializer() {
        return ModRecipeSerializers.STEAM_SMELTING.get();
    }

    @Override
    public RecipeType<? extends Recipe<SteamSmeltingRecipeInput>> getType() {
        return ModRecipeTypes.STEAM_SMELTING.get();
    }

    @Nullable
    public Ingredient getPrimaryIngredient() {
        return primaryIngredient;
    }

    public int getPrimaryCount() {
        return primaryCount;
    }

    @Nullable
    public Ingredient getSecondaryIngredient() {
        return secondaryIngredient;
    }

    public int getSecondaryCount() {
        return secondaryCount;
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
        private static final Codec<TagKey<Item>> ITEM_TAG_CODEC = TagKey.codec(Registries.ITEM);
        private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_STACK_STREAM =
                ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

        public static final MapCodec<SteamSmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("primary_ingredient").forGetter(r -> r.primaryIngredient),
                Codec.INT.optionalFieldOf("primary_count", 1).forGetter(r -> r.primaryCount),
                Ingredient.CODEC.optionalFieldOf("secondary_ingredient")
                        .forGetter(r -> Optional.ofNullable(r.secondaryIngredient)),
                Codec.INT.optionalFieldOf("secondary_count", 0).forGetter(r -> r.secondaryCount),
                ItemStackTemplate.CODEC.optionalFieldOf("result").forGetter(r -> Optional.ofNullable(r.result)),
                ITEM_TAG_CODEC.optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of())
                        .forGetter(r -> r.preferredNamespaces),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, (primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result,
                resultTag, resultCount, preferredNamespaces, ticks, minBar, maxBar) ->
                new SteamSmeltingRecipe(primaryIngredient, primaryCount, secondaryIngredient.orElse(null),
                        secondaryCount, result.orElse(null), resultTag, resultCount, preferredNamespaces,
                        ticks, minBar, maxBar)));

        public static final StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.primaryIngredient);
                    ByteBufCodecs.VAR_INT.encode(buf, r.primaryCount);
                    Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.encode(buf, Optional.ofNullable(r.secondaryIngredient));
                    ByteBufCodecs.VAR_INT.encode(buf, r.secondaryCount);
                    OPTIONAL_STACK_STREAM.encode(buf, Optional.ofNullable(r.result));
                    ByteBufCodecs.optional(itemTagStream()).encode(buf, r.resultTag);
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    stringListStream().encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new SteamSmeltingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.OPTIONAL_CONTENTS_STREAM_CODEC.decode(buf).orElse(null),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        OPTIONAL_STACK_STREAM.decode(buf).orElse(null),
                        ByteBufCodecs.optional(itemTagStream()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        stringListStream().decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        public static RecipeSerializer<SteamSmeltingRecipe> create() {
            return new RecipeSerializer<>(CODEC, STREAM_CODEC);
        }

        private Serializer() {
        }
    }
}
