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

public class SawingRecipe implements Recipe<SawingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "sawing/unbound");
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

    public SawingRecipe(ResourceLocation id, Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks, Optional<TagKey<Item>> resultTag, int resultCount,
            Optional<TagKey<Item>> byproductTag, int byproductCount, List<String> preferredNamespaces) {
        this(input, output, secondaryOutput, secondaryChance, ticks, resultTag, resultCount,
                byproductTag, byproductCount, preferredNamespaces);
        if (id != null) {
            this.id = id;
        }
    }

    public SawingRecipe(ResourceLocation id, Ingredient input, ItemStack output, ItemStack secondaryOutput,
            float secondaryChance, int ticks) {
        this(id, input, output, secondaryOutput, secondaryChance, ticks,
                Optional.empty(), 1, Optional.empty(), 1, List.of());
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
    public ItemStack resolveResult(RegistryAccess registries) {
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
    public ItemStack resolveSecondary(RegistryAccess registries) {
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
    public ItemStack assemble(SawingRecipeInput input, RegistryAccess registries) {
        return resolveResult(registries);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return resolveResult(registries);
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

    public static class Serializer implements RecipeSerializer<SawingRecipe> {

        @Override
        public SawingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack output = MoltaRecipeJsonHelper.itemStack(json, "output");
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.itemStack(json, "secondary_output");
            float secondaryChance = MoltaRecipeJsonHelper.getFloat(json, "secondary_chance", 0.0F);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 40);
            Optional<TagKey<Item>> resultTag = optionalItemTag(json, "result_tag", "result_tag");
            int resultCount = optionalInt(json, "result_count", "result_count", 1);
            Optional<TagKey<Item>> byproductTag = optionalItemTag(json, "byproduct_tag", "secondary_tag");
            int byproductCount = optionalInt(json, "byproduct_count", "secondary_count", 1);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            return new SawingRecipe(recipeId, input, output, secondaryOutput, secondaryChance, ticks,
                    resultTag, resultCount, byproductTag, byproductCount, preferredNamespaces);
        }

        @Override
        public @Nullable SawingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack output = MoltaRecipeJsonHelper.readItemStack(buf);
            ItemStack secondaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            float secondaryChance = buf.readFloat();
            int ticks = buf.readVarInt();
            Optional<TagKey<Item>> resultTag = readOptionalItemTag(buf);
            int resultCount = buf.readVarInt();
            Optional<TagKey<Item>> byproductTag = readOptionalItemTag(buf);
            int byproductCount = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            return new SawingRecipe(recipeId, input, output, secondaryOutput, secondaryChance, ticks,
                    resultTag, resultCount, byproductTag, byproductCount, preferredNamespaces);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SawingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.output);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.secondaryOutput);
            buf.writeFloat(recipe.secondaryChance);
            buf.writeVarInt(recipe.ticks);
            writeOptionalItemTag(buf, recipe.resultTag);
            buf.writeVarInt(recipe.resultCount);
            writeOptionalItemTag(buf, recipe.byproductTag);
            buf.writeVarInt(recipe.byproductCount);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
        }
    }
}
