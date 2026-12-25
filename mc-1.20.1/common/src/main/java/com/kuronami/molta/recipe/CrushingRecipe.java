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

public class CrushingRecipe implements Recipe<CrushingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "crushing/unbound");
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

    public CrushingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> secondaryTag, int secondaryCount, List<String> preferredNamespaces) {
        this(id, input, primaryOutput, secondaryOutput, secondaryChance, ticks, resultTag, resultCount,
                secondaryTag, secondaryCount, preferredNamespaces, 0.0F, 0.0F);
    }

    public CrushingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> secondaryTag, int secondaryCount, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this(input, primaryOutput, secondaryOutput, secondaryChance, ticks, resultTag, resultCount,
                secondaryTag, secondaryCount, preferredNamespaces, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
    }

    public CrushingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(id, input, primaryOutput, secondaryOutput, secondaryChance, ticks,
                Optional.empty(), 1, Optional.empty(), 1, List.of());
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
    public ItemStack resolvePrimary(RegistryAccess registries) {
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
    public ItemStack resolveSecondary(RegistryAccess registries) {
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
    public ItemStack assemble(CrushingRecipeInput input, RegistryAccess registries) {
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

    public static class Serializer implements RecipeSerializer<CrushingRecipe> {

        @Override
        public CrushingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack primaryOutput = MoltaRecipeJsonHelper.itemStack(json, "primary_output");
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.itemStack(json, "secondary_output");
            float secondaryChance = MoltaRecipeJsonHelper.getFloat(json, "secondary_chance", 0.0F);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 100);
            Optional<TagKey<Item>> resultTag = optionalItemTag(json, "result_tag");
            int resultCount = MoltaRecipeJsonHelper.getInt(json, "result_count", 1);
            Optional<TagKey<Item>> secondaryTag = optionalItemTag(json, "secondary_tag");
            int secondaryCount = MoltaRecipeJsonHelper.getInt(json, "secondary_count", 1);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new CrushingRecipe(recipeId, input, primaryOutput, secondaryOutput, secondaryChance, ticks,
                    resultTag, resultCount, secondaryTag, secondaryCount, preferredNamespaces, minBar, maxBar);
        }

        @Override
        public @Nullable CrushingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack primaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            float secondaryChance = buf.readFloat();
            int ticks = buf.readVarInt();
            Optional<TagKey<Item>> resultTag = readOptionalItemTag(buf);
            int resultCount = buf.readVarInt();
            Optional<TagKey<Item>> secondaryTag = readOptionalItemTag(buf);
            int secondaryCount = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new CrushingRecipe(recipeId, input, primaryOutput, secondaryOutput, secondaryChance, ticks,
                    resultTag, resultCount, secondaryTag, secondaryCount, preferredNamespaces, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CrushingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.primaryOutput);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.secondaryOutput);
            buf.writeFloat(recipe.secondaryChance);
            buf.writeVarInt(recipe.ticks);
            writeOptionalItemTag(buf, recipe.resultTag);
            buf.writeVarInt(recipe.resultCount);
            writeOptionalItemTag(buf, recipe.secondaryTag);
            buf.writeVarInt(recipe.secondaryCount);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
