package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SteamSmeltingRecipe implements Recipe<SteamSmeltingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "steam_smelting/unbound");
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

    public SteamSmeltingRecipe(ResourceLocation id, Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result, int ticks) {
        this(id, primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result,
                Optional.empty(), 1, List.of(), ticks, 0.0F, 0.0F);
    }

    public SteamSmeltingRecipe(ResourceLocation id, Ingredient primaryIngredient, int primaryCount,
            Ingredient secondaryIngredient, int secondaryCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, List<String> preferredNamespaces,
            int ticks, float minBar, float maxBar) {
        this(primaryIngredient, primaryCount, secondaryIngredient, secondaryCount, result,
                resultTag, resultCount, preferredNamespaces, ticks, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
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
        Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(picked));
        return item == null ? ItemStack.EMPTY : new ItemStack(item, resultCount);
    }

    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    @Override
    public ItemStack assemble(SteamSmeltingRecipeInput input, RegistryAccess registries) {
        return resolveResult();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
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
    public ResourceLocation getId() {
        return id;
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

    private static Optional<TagKey<Item>> optionalItemTag(JsonObject json, String key) {
        ResourceLocation tagId = MoltaRecipeJsonHelper.optionalId(json, key);
        return tagId == null ? Optional.empty() : Optional.of(TagKey.create(Registries.ITEM, tagId));
    }

    private static Optional<TagKey<Item>> readOptionalItemTag(FriendlyByteBuf buf) {
        return buf.readBoolean() ? Optional.of(MoltaRecipeJsonHelper.readItemTag(buf)) : Optional.empty();
    }

    private static void writeOptionalItemTag(FriendlyByteBuf buf, Optional<TagKey<Item>> tag) {
        buf.writeBoolean(tag.isPresent());
        tag.ifPresent(value -> MoltaRecipeJsonHelper.writeItemTag(buf, value));
    }

    public static class Serializer implements RecipeSerializer<SteamSmeltingRecipe> {

        @Override
        public SteamSmeltingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient primaryIngredient = MoltaRecipeJsonHelper.ingredient(json, "primary_ingredient");
            int primaryCount = MoltaRecipeJsonHelper.getInt(json, "primary_count", 1);
            Ingredient secondaryIngredient = MoltaRecipeJsonHelper.ingredient(json, "secondary_ingredient");
            int secondaryCount = MoltaRecipeJsonHelper.getInt(json, "secondary_count", 0);
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            Optional<TagKey<Item>> resultTag = optionalItemTag(json, "result_tag");
            int resultCount = MoltaRecipeJsonHelper.getInt(json, "result_count", 1);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 80);
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new SteamSmeltingRecipe(recipeId, primaryIngredient, primaryCount,
                    secondaryIngredient, secondaryCount, result, resultTag, resultCount,
                    preferredNamespaces, ticks, minBar, maxBar);
        }

        @Override
        public @Nullable SteamSmeltingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient primaryIngredient = MoltaRecipeJsonHelper.readIngredient(buf);
            int primaryCount = buf.readVarInt();
            Ingredient secondaryIngredient = MoltaRecipeJsonHelper.readIngredient(buf);
            int secondaryCount = buf.readVarInt();
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> resultTag = readOptionalItemTag(buf);
            int resultCount = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            int ticks = buf.readVarInt();
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new SteamSmeltingRecipe(recipeId, primaryIngredient, primaryCount,
                    secondaryIngredient, secondaryCount, result, resultTag, resultCount,
                    preferredNamespaces, ticks, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SteamSmeltingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.primaryIngredient);
            buf.writeVarInt(recipe.primaryCount);
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.secondaryIngredient);
            buf.writeVarInt(recipe.secondaryCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            writeOptionalItemTag(buf, recipe.resultTag);
            buf.writeVarInt(recipe.resultCount);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeVarInt(recipe.ticks);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
