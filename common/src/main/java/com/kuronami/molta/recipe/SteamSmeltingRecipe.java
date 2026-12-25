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

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private final Ingredient primaryIngredient;
    private final int primaryCount;
    private final Ingredient secondaryIngredient;
    private final int secondaryCount;
    private final ItemStack result;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final List<String> preferredNamespaces;
    private final int ticks;
    private final float minBar;
    private final float maxBar;

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result,
                Optional.empty(), 1, List.of(), ticks, 0.0F, 0.0F);
    }

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks,
            float minBar, float maxBar) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result,
                Optional.empty(), 1, List.of(), ticks, minBar, maxBar);
    }

    public SteamSmeltingRecipe(Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, List<String> preferredNamespaces,
            int ticks, float minBar, float maxBar) {
        this.primaryIngredient = primaryIngredient == null ? Ingredient.EMPTY : primaryIngredient;
        this.primaryCount = Math.max(1, primaryCount);
        this.secondaryIngredient = secondaryIngredient == null ? Ingredient.EMPTY : secondaryIngredient;
        this.secondaryCount = Math.max(0, secondaryCount);
        this.result = result == null ? ItemStack.EMPTY : result;
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.ticks = Math.max(1, ticks);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    @Override
    public boolean matches(SteamSmeltingRecipeInput input, Level level) {
        ItemStack primary = input.primary();
        if (primary.isEmpty() || primary.getCount() < primaryCount || !primaryIngredient.test(primary)) {
            return false;
        }
        if (secondaryCount > 0) {
            ItemStack secondary = input.secondary();
            if (secondary.isEmpty() || secondary.getCount() < secondaryCount || !secondaryIngredient.test(secondary)) {
                return false;
            }
        }
        return !hasUnresolvedOutput();
    }

    public ItemStack resolveResult() {
        if (resultTag.isEmpty()) {
            return result.copy();
        }
        List<String> candidates = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(resultTag.get())) {
            holder.unwrapKey().ifPresent(k -> candidates.add(k.location().toString()));
        }
        String picked = TagOutputResolverLogic.selectPreferred(candidates, preferredNamespaces);
        if (picked == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(picked));
        return item == null ? ItemStack.EMPTY : new ItemStack(item, resultCount);
    }

    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input, HolderLookup.Provider registries) {
        return resolveResult();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return resolveResult();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(primaryIngredient);
        if (secondaryCount > 0) {
            list.add(secondaryIngredient);
        }
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.STEAM_SMELTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.STEAM_SMELTING.get();
    }

    public Ingredient getPrimaryIngredient() {
        return primaryIngredient;
    }

    public int getPrimaryCount() {
        return primaryCount;
    }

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

    public static class Serializer implements RecipeSerializer<SteamSmeltingRecipe> {
        private static final Codec<TagKey<Item>> ITEM_TAG_CODEC = TagKey.codec(Registries.ITEM);

        private final MapCodec<SteamSmeltingRecipe> codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("primary_ingredient").forGetter(r -> r.primaryIngredient),
                Codec.INT.optionalFieldOf("primary_count", 1).forGetter(r -> r.primaryCount),
                Ingredient.CODEC.optionalFieldOf("secondary_ingredient", Ingredient.EMPTY).forGetter(r -> r.secondaryIngredient),
                Codec.INT.optionalFieldOf("secondary_count", 0).forGetter(r -> r.secondaryCount),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(r -> r.result),
                ITEM_TAG_CODEC.optionalFieldOf("result_tag").forGetter(r -> r.resultTag),
                Codec.INT.optionalFieldOf("result_count", 1).forGetter(r -> r.resultCount),
                Codec.STRING.listOf().optionalFieldOf("preferred_namespaces", List.of()).forGetter(r -> r.preferredNamespaces),
                Codec.INT.optionalFieldOf("ticks", 80).forGetter(r -> r.ticks),
                Codec.FLOAT.optionalFieldOf("min_bar", 0.0F).forGetter(r -> r.minBar),
                Codec.FLOAT.optionalFieldOf("max_bar", 0.0F).forGetter(r -> r.maxBar)
        ).apply(instance, SteamSmeltingRecipe::new));

        private final StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> streamCodec = StreamCodec.of(
                (buf, r) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.primaryIngredient);
                    ByteBufCodecs.VAR_INT.encode(buf, r.primaryCount);
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.secondaryIngredient);
                    ByteBufCodecs.VAR_INT.encode(buf, r.secondaryCount);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result);
                    ByteBufCodecs.optional(net.minecraft.resources.ResourceLocation.STREAM_CODEC)
                            .encode(buf, r.resultTag.map(TagKey::location));
                    ByteBufCodecs.VAR_INT.encode(buf, r.resultCount);
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, r.preferredNamespaces);
                    ByteBufCodecs.VAR_INT.encode(buf, r.ticks);
                    ByteBufCodecs.FLOAT.encode(buf, r.minBar);
                    ByteBufCodecs.FLOAT.encode(buf, r.maxBar);
                },
                buf -> new SteamSmeltingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ByteBufCodecs.optional(net.minecraft.resources.ResourceLocation.STREAM_CODEC)
                                .decode(buf).map(id -> TagKey.create(Registries.ITEM, id)),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf)));

        @Override
        public MapCodec<SteamSmeltingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SteamSmeltingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
