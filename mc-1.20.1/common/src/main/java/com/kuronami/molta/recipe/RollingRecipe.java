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

public class RollingRecipe implements Recipe<RollingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "rolling/unbound");
    private final Ingredient input;
    private final int inputCount;
    private final ItemStack result;
    private final Optional<TagKey<Item>> resultTag;
    private final int resultCount;
    private final int ticks;
    private final List<String> preferredNamespaces;
    private final float minBar;
    private final float maxBar;

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result, int ticks) {
        this(input, inputCount, result, Optional.empty(), 1, ticks, List.of());
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result) {
        this(input, inputCount, result, 60);
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, int ticks,
            List<String> preferredNamespaces) {
        this(input, inputCount, result, resultTag, resultCount, ticks, preferredNamespaces, 0.0F, 0.0F);
    }

    public RollingRecipe(Ingredient input, int inputCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, int ticks,
            List<String> preferredNamespaces, float minBar, float maxBar) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.resultCount = Math.max(1, resultCount);
        this.ticks = Math.max(1, ticks);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    public RollingRecipe(ResourceLocation id, Ingredient input, int inputCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, int ticks, List<String> preferredNamespaces) {
        this(id, input, inputCount, result, resultTag, resultCount, ticks, preferredNamespaces, 0.0F, 0.0F);
    }

    public RollingRecipe(ResourceLocation id, Ingredient input, int inputCount, ItemStack result,
            Optional<TagKey<Item>> resultTag, int resultCount, int ticks, List<String> preferredNamespaces,
            float minBar, float maxBar) {
        this(input, inputCount, result, resultTag, resultCount, ticks, preferredNamespaces, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
    }

    public RollingRecipe(ResourceLocation id, Ingredient input, int inputCount, ItemStack result, int ticks) {
        this(id, input, inputCount, result, Optional.empty(), 1, ticks, List.of());
    }

    @Override
    public boolean matches(RollingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        if (stack.isEmpty() || stack.getCount() < inputCount || !this.input.test(stack)) {
            return false;
        }
        return !hasUnresolvedOutput();
    }

    /** Resolves the concrete result stack; empty when a result tag has no members in this level. */
    public ItemStack resolveResult() {
        if (!resultTag.isPresent()) {
            return result.copy();
        }
        return resolveTag(resultTag.get(), preferredNamespaces, resultCount);
    }

    /** Resolves the concrete result stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveResult(RegistryAccess registries) {
        if (!resultTag.isPresent()) {
            return result.copy();
        }
        if (registries == null) {
            return ItemStack.EMPTY;
        }
        return resolveResult();
    }

    /** True when the recipe uses a result tag that currently resolves to no item. */
    public boolean hasUnresolvedOutput() {
        return resultTag.isPresent() && resolveResult().isEmpty();
    }

    @Override
    public ItemStack assemble(RollingRecipeInput input, RegistryAccess registries) {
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
        return ModRecipeSerializers.ROLLING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.ROLLING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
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

    public static class Serializer implements RecipeSerializer<RollingRecipe> {

        @Override
        public RollingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            int inputCount = MoltaRecipeJsonHelper.getInt(json, "input_count", 1);
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            ResourceLocation resultTagId = MoltaRecipeJsonHelper.optionalId(json, "result_tag");
            Optional<TagKey<Item>> resultTag = resultTagId == null
                    ? Optional.empty()
                    : Optional.of(TagKey.create(Registries.ITEM, resultTagId));
            int resultCount = MoltaRecipeJsonHelper.getInt(json, "result_count", 1);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 60);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new RollingRecipe(recipeId, input, inputCount, result, resultTag, resultCount, ticks,
                    preferredNamespaces, minBar, maxBar);
        }

        @Override
        public @Nullable RollingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputCount = buf.readVarInt();
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> resultTag = buf.readBoolean()
                    ? Optional.of(MoltaRecipeJsonHelper.readItemTag(buf))
                    : Optional.empty();
            int resultCount = buf.readVarInt();
            int ticks = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new RollingRecipe(recipeId, input, inputCount, result, resultTag, resultCount, ticks,
                    preferredNamespaces, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, RollingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            buf.writeVarInt(recipe.inputCount);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeBoolean(recipe.resultTag.isPresent());
            recipe.resultTag.ifPresent(tag -> MoltaRecipeJsonHelper.writeItemTag(buf, tag));
            buf.writeVarInt(recipe.resultCount);
            buf.writeVarInt(recipe.ticks);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
