package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.TagOutputResolverLogic;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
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
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CastingRecipe implements Recipe<CastingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "casting/unbound");
    private final TagKey<Fluid> fluid;
    private final int amount;
    private final Ingredient cast;
    private final ItemStack result;
    private final Optional<TagKey<Item>> resultTag;
    private final int ticks;
    private final int resultCount;
    private final List<String> preferredNamespaces;
    private final boolean consumeCast;

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks) {
        this(fluid, amount, cast, result, resultTag, ticks, 1, List.of(), false);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount,
            List<String> preferredNamespaces) {
        this(fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, false);
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount,
            List<String> preferredNamespaces, boolean consumeCast) {
        this.fluid = fluid;
        this.amount = Math.max(1, amount);
        this.cast = cast == null ? Ingredient.EMPTY : cast;
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.resultTag = resultTag == null ? Optional.empty() : resultTag;
        this.ticks = Math.max(1, ticks);
        this.resultCount = Math.max(1, resultCount);
        this.preferredNamespaces = preferredNamespaces == null ? List.of() : List.copyOf(preferredNamespaces);
        this.consumeCast = consumeCast;
    }

    public CastingRecipe(TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result, int ticks) {
        this(fluid, amount, cast, result, Optional.empty(), ticks);
    }

    public CastingRecipe(ResourceLocation id, TagKey<Fluid> fluid, int amount, Ingredient cast, ItemStack result,
            Optional<TagKey<Item>> resultTag, int ticks, int resultCount, List<String> preferredNamespaces,
            boolean consumeCast) {
        this(fluid, amount, cast, result, resultTag, ticks, resultCount, preferredNamespaces, consumeCast);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(CastingRecipeInput input, Level level) {
        MoltaFluidStack stack = input.fluid();
        if (stack.isEmpty() || !stack.getFluid().is(fluid) || stack.getAmount() < amount) {
            return false;
        }
        ItemStack castStack = input.cast();
        return !castStack.isEmpty() && cast.test(castStack);
    }

    /** Resolves the concrete result stack; empty when a result tag has no members in this level. */
    public ItemStack resolveResult(Level level) {
        if (level == null) {
            return resultTag.isPresent() ? ItemStack.EMPTY : result.copy();
        }
        return resolveResult(level.registryAccess());
    }

    /** Resolves the concrete result stack via the item registry; empty when the tag has no members. */
    public ItemStack resolveResult(RegistryAccess registries) {
        if (resultTag.isPresent()) {
            var holderSet = BuiltInRegistries.ITEM.getTag(resultTag.get());
            if (holderSet.isPresent()) {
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
                        return new ItemStack(items.get(index), resultCount);
                    }
                }
            }
            return ItemStack.EMPTY;
        }
        return result.copy();
    }

    @Override
    public ItemStack assemble(CastingRecipeInput input, RegistryAccess registries) {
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
        list.add(cast);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.CASTING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.CASTING.get();
    }

    public TagKey<Fluid> getFluid() {
        return fluid;
    }

    public int getAmount() {
        return amount;
    }

    public Ingredient getCast() {
        return cast;
    }

    public ItemStack getResult() {
        return result.copy();
    }

    public Optional<TagKey<Item>> getResultTag() {
        return resultTag;
    }

    public int getTicks() {
        return ticks;
    }

    public int getResultCount() {
        return resultCount;
    }

    public List<String> getPreferredNamespaces() {
        return preferredNamespaces;
    }

    public boolean isConsumeCast() {
        return consumeCast;
    }

    /** Batch cap: coating recipes (consume_cast) are limited by the base stack count. */
    public static int batchLimit(boolean consumeCast, int batch, int castCount) {
        return com.kuronami.molta.logic.MoltenCoatingLogic.batchLimit(consumeCast, batch, castCount);
    }

    public static class Serializer implements RecipeSerializer<CastingRecipe> {

        @Override
        public CastingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            TagKey<Fluid> fluid = MoltaRecipeJsonHelper.fluidTag(json, "fluid");
            int amount = MoltaRecipeJsonHelper.getInt(json, "amount", 0);
            Ingredient cast = MoltaRecipeJsonHelper.ingredient(json, "cast");
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            ResourceLocation resultTagId = MoltaRecipeJsonHelper.optionalId(json, "result_tag");
            Optional<TagKey<Item>> resultTag = resultTagId == null
                    ? Optional.empty()
                    : Optional.of(TagKey.create(Registries.ITEM, resultTagId));
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 80);
            int resultCount = MoltaRecipeJsonHelper.getInt(json, "result_count", 1);
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.stringList(json, "preferred_namespaces");
            boolean consumeCast = MoltaRecipeJsonHelper.getBoolean(json, "consume_cast", false);
            return new CastingRecipe(recipeId, fluid, amount, cast, result, resultTag, ticks,
                    resultCount, preferredNamespaces, consumeCast);
        }

        @Override
        public @Nullable CastingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            TagKey<Fluid> fluid = MoltaRecipeJsonHelper.readFluidTag(buf);
            int amount = buf.readVarInt();
            Ingredient cast = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            Optional<TagKey<Item>> resultTag = buf.readBoolean()
                    ? Optional.of(MoltaRecipeJsonHelper.readItemTag(buf))
                    : Optional.empty();
            int ticks = buf.readVarInt();
            int resultCount = buf.readVarInt();
            List<String> preferredNamespaces = MoltaRecipeJsonHelper.readStringList(buf);
            boolean consumeCast = buf.readBoolean();
            return new CastingRecipe(recipeId, fluid, amount, cast, result, resultTag, ticks,
                    resultCount, preferredNamespaces, consumeCast);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CastingRecipe recipe) {
            MoltaRecipeJsonHelper.writeFluidTag(buf, recipe.fluid);
            buf.writeVarInt(recipe.amount);
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.cast);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeBoolean(recipe.resultTag.isPresent());
            recipe.resultTag.ifPresent(tag -> MoltaRecipeJsonHelper.writeItemTag(buf, tag));
            buf.writeVarInt(recipe.ticks);
            buf.writeVarInt(recipe.resultCount);
            MoltaRecipeJsonHelper.writeStringList(buf, recipe.preferredNamespaces);
            buf.writeBoolean(recipe.consumeCast);
        }
    }
}
