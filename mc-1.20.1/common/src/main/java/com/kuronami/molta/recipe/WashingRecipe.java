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

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "washing/unbound");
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

    public WashingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput,
            Optional<TagKey<Item>> primaryOutputTag, int primaryOutputCount,
            ItemStack bonusPrimaryNugget, Optional<TagKey<Item>> bonusPrimaryNuggetTag, int bonusPrimaryNuggetCount,
            float bonusPrimaryChance,
            ItemStack bonusByproductNugget, Optional<TagKey<Item>> bonusByproductNuggetTag, int bonusByproductNuggetCount,
            float bonusByproductChance, int waterMb, int ticks, List<String> preferredNamespaces) {
        this(id, input, primaryOutput, primaryOutputTag, primaryOutputCount, bonusPrimaryNugget, bonusPrimaryNuggetTag,
                bonusPrimaryNuggetCount, bonusPrimaryChance, bonusByproductNugget, bonusByproductNuggetTag,
                bonusByproductNuggetCount, bonusByproductChance, waterMb, ticks, preferredNamespaces, 0.0F, 0.0F);
    }

    public WashingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput,
            Optional<TagKey<Item>> primaryOutputTag, int primaryOutputCount,
            ItemStack bonusPrimaryNugget, Optional<TagKey<Item>> bonusPrimaryNuggetTag, int bonusPrimaryNuggetCount,
            float bonusPrimaryChance,
            ItemStack bonusByproductNugget, Optional<TagKey<Item>> bonusByproductNuggetTag, int bonusByproductNuggetCount,
            float bonusByproductChance, int waterMb, int ticks, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this(input, primaryOutput, primaryOutputTag, primaryOutputCount, bonusPrimaryNugget, bonusPrimaryNuggetTag,
                bonusPrimaryNuggetCount, bonusPrimaryChance, bonusByproductNugget, bonusByproductNuggetTag,
                bonusByproductNuggetCount, bonusByproductChance, waterMb, ticks, preferredNamespaces, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
    }

    public WashingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this(id, input, primaryOutput, Optional.empty(), 1, bonusPrimaryNugget, Optional.empty(), 1,
                bonusPrimaryChance, bonusByproductNugget, Optional.empty(), 1, bonusByproductChance,
                waterMb, ticks, List.of());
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
    public ItemStack resolvePrimary(RegistryAccess registries) {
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

    /** Resolves the concrete bonus primary nugget stack via the item registry; empty when its tag has no members. */
    public ItemStack resolveBonusPrimary(RegistryAccess registries) {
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
    public ItemStack resolveBonusByproduct(RegistryAccess registries) {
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
    public ItemStack assemble(WashingRecipeInput input, RegistryAccess registries) {
        return resolvePrimary(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return resolvePrimary(registries);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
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

    private static Optional<TagKey<Item>> optionalItemTag(JsonObject json, String primaryKey, String fallbackKey) {
        ResourceLocation tagId = MoltaRecipeJsonHelper.optionalId(json, primaryKey);
        if (tagId == null) {
            tagId = MoltaRecipeJsonHelper.optionalId(json, fallbackKey);
        }
        return tagId == null ? Optional.empty() : Optional.of(TagKey.create(Registries.ITEM, tagId));
    }

    private static int optionalInt(JsonObject json, String primaryKey, String fallbackKey, int defaultValue) {
        if (json.has(primaryKey) && !json.get(primaryKey).isJsonNull()) {
            return MoltaRecipeJsonHelper.getInt(json, primaryKey, defaultValue);
        }
        return MoltaRecipeJsonHelper.getInt(json, fallbackKey, defaultValue);
    }

    private static Optional<TagKey<Item>> readOptionalItemTag(FriendlyByteBuf buf) {
        return buf.readBoolean() ? Optional.of(MoltaRecipeJsonHelper.readItemTag(buf)) : Optional.empty();
    }

    private static void writeOptionalItemTag(FriendlyByteBuf buf, Optional<TagKey<Item>> tag) {
        buf.writeBoolean(tag.isPresent());
        tag.ifPresent(value -> MoltaRecipeJsonHelper.writeItemTag(buf, value));
    }

    public static class Serializer implements RecipeSerializer<WashingRecipe> {

        @Override
        public WashingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack primaryOutput = MoltaRecipeJsonHelper.itemStack(json, "primary_output");
            Optional<TagKey<Item>> primaryOutputTag = optionalItemTag(json, "primary_output_tag", "result_tag");
            int primaryOutputCount = optionalInt(json, "primary_output_count", "result_count", 1);
            ItemStack bonusPrimaryNugget = MoltaRecipeJsonHelper.itemStack(json, "bonus_primary_nugget");
            Optional<TagKey<Item>> bonusPrimaryNuggetTag =
                    optionalItemTag(json, "bonus_primary_nugget_tag", "secondary_tag");
            int bonusPrimaryNuggetCount =
                    optionalInt(json, "bonus_primary_nugget_count", "secondary_count", 1);
            float bonusPrimaryChance = MoltaRecipeJsonHelper.getFloat(json, "bonus_primary_chance", 0.0F);
            ItemStack bonusByproductNugget = MoltaRecipeJsonHelper.itemStack(json, "bonus_byproduct_nugget");
            Optional<TagKey<Item>> bonusByproductNuggetTag =
                    optionalItemTag(json, "bonus_byproduct_nugget_tag", "tertiary_tag");
            int bonusByproductNuggetCount =
                    optionalInt(json, "bonus_byproduct_nugget_count", "tertiary_count", 1);
            float bonusByproductChance = MoltaRecipeJsonHelper.getFloat(json, "bonus_byproduct_chance", 0.0F);
            int waterMb = MoltaRecipeJsonHelper.getInt(json, "water_mb", 1000);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 100);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new WashingRecipe(recipeId, input, primaryOutput, primaryOutputTag, primaryOutputCount,
                    bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                    bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                    waterMb, ticks, preferredNamespaces, minBar, maxBar);
        }

        @Override
        public @Nullable WashingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack primaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> primaryOutputTag = readOptionalItemTag(buf);
            int primaryOutputCount = buf.readVarInt();
            ItemStack bonusPrimaryNugget = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> bonusPrimaryNuggetTag = readOptionalItemTag(buf);
            int bonusPrimaryNuggetCount = buf.readVarInt();
            float bonusPrimaryChance = buf.readFloat();
            ItemStack bonusByproductNugget = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> bonusByproductNuggetTag = readOptionalItemTag(buf);
            int bonusByproductNuggetCount = buf.readVarInt();
            float bonusByproductChance = buf.readFloat();
            int waterMb = buf.readVarInt();
            int ticks = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new WashingRecipe(recipeId, input, primaryOutput, primaryOutputTag, primaryOutputCount,
                    bonusPrimaryNugget, bonusPrimaryNuggetTag, bonusPrimaryNuggetCount, bonusPrimaryChance,
                    bonusByproductNugget, bonusByproductNuggetTag, bonusByproductNuggetCount, bonusByproductChance,
                    waterMb, ticks, preferredNamespaces, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WashingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.primaryOutput);
            writeOptionalItemTag(buf, recipe.primaryOutputTag);
            buf.writeVarInt(recipe.primaryOutputCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.bonusPrimaryNugget);
            writeOptionalItemTag(buf, recipe.bonusPrimaryNuggetTag);
            buf.writeVarInt(recipe.bonusPrimaryNuggetCount);
            buf.writeFloat(recipe.bonusPrimaryChance);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.bonusByproductNugget);
            writeOptionalItemTag(buf, recipe.bonusByproductNuggetTag);
            buf.writeVarInt(recipe.bonusByproductNuggetCount);
            buf.writeFloat(recipe.bonusByproductChance);
            buf.writeVarInt(recipe.waterMb);
            buf.writeVarInt(recipe.ticks);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
