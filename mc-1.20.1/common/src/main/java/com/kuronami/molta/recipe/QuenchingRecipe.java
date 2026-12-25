package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Quenching bath recipe: one item input plus a quench fluid produce one
 * item output. The bath itself consumes superheated steam while working.
 */
public class QuenchingRecipe implements Recipe<QuenchingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "quenching/unbound");
    private final Ingredient input;
    private final int inputCount;
    private final MoltaFluidStack quenchFluid;
    private final ItemStack result;
    private final int ticks;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks) {
        this(input, inputCount, quenchFluid, result, ticks, Optional.empty(), 0.0F, 0.0F);
    }

    public QuenchingRecipe(Ingredient input, int inputCount, MoltaFluidStack quenchFluid, ItemStack result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.inputCount = Math.max(1, inputCount);
        this.quenchFluid = quenchFluid == null ? MoltaFluidStack.EMPTY : quenchFluid.copy();
        this.result = result == null ? ItemStack.EMPTY : result;
        this.ticks = Math.max(1, ticks);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    public QuenchingRecipe(ResourceLocation id, Ingredient input, int inputCount, MoltaFluidStack quenchFluid,
            ItemStack result, int ticks) {
        this(id, input, inputCount, quenchFluid, result, ticks, Optional.empty(), 0.0F, 0.0F);
    }

    public QuenchingRecipe(ResourceLocation id, Ingredient input, int inputCount, MoltaFluidStack quenchFluid,
            ItemStack result, int ticks, Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this(input, inputCount, quenchFluid, result, ticks, inputFluidTag, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(QuenchingRecipeInput input, Level level) {
        ItemStack item = input.item();
        if (item.isEmpty() || item.getCount() < inputCount || !this.input.test(item)) {
            return false;
        }
        MoltaFluidStack fluid = input.fluid();
        if (fluid.isEmpty() || quenchFluid.isEmpty()) {
            return false;
        }
        boolean fluidMatches = inputFluidTag.isPresent()
                ? fluid.is(inputFluidTag.get())
                : fluid.getFluid() == quenchFluid.getFluid();
        return fluidMatches && fluid.getAmount() >= quenchFluid.getAmount();
    }

    @Override
    public ItemStack assemble(QuenchingRecipeInput input, RegistryAccess registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return result;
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
        return ModRecipeSerializers.QUENCHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.QUENCHING.get();
    }

    public Ingredient getInput() {
        return input;
    }

    public int getInputCount() {
        return inputCount;
    }

    public MoltaFluidStack getQuenchFluid() {
        return quenchFluid.copy();
    }

    public ItemStack getResult() {
        return result;
    }

    public int getTicks() {
        return ticks;
    }

    public Optional<TagKey<Fluid>> getInputFluidTag() {
        return inputFluidTag;
    }

    public float minBar() {
        return minBar;
    }

    public float maxBar() {
        return maxBar;
    }

    private static Optional<TagKey<Fluid>> optionalFluidTag(JsonObject json, String key) {
        ResourceLocation tagId = MoltaRecipeJsonHelper.optionalId(json, key);
        return tagId == null ? Optional.empty() : Optional.of(TagKey.create(Registries.FLUID, tagId));
    }

    private static Optional<TagKey<Fluid>> readOptionalFluidTag(FriendlyByteBuf buf) {
        return buf.readBoolean() ? Optional.of(MoltaRecipeJsonHelper.readFluidTag(buf)) : Optional.empty();
    }

    private static void writeOptionalFluidTag(FriendlyByteBuf buf, Optional<TagKey<Fluid>> tag) {
        buf.writeBoolean(tag.isPresent());
        tag.ifPresent(value -> MoltaRecipeJsonHelper.writeFluidTag(buf, value));
    }

    public static class Serializer implements RecipeSerializer<QuenchingRecipe> {

        @Override
        public QuenchingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            int inputCount = MoltaRecipeJsonHelper.getInt(json, "input_count", 1);
            MoltaFluidStack quenchFluid = MoltaRecipeJsonHelper.fluidStack(json, "quench_fluid");
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 60);
            Optional<TagKey<Fluid>> inputFluidTag = optionalFluidTag(json, "input_fluid_tag");
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new QuenchingRecipe(recipeId, input, inputCount, quenchFluid, result, ticks,
                    inputFluidTag, minBar, maxBar);
        }

        @Override
        public @Nullable QuenchingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputCount = buf.readVarInt();
            MoltaFluidStack quenchFluid = MoltaRecipeJsonHelper.readFluidStack(buf);
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            int ticks = buf.readVarInt();
            Optional<TagKey<Fluid>> inputFluidTag = readOptionalFluidTag(buf);
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new QuenchingRecipe(recipeId, input, inputCount, quenchFluid, result, ticks,
                    inputFluidTag, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, QuenchingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            buf.writeVarInt(recipe.inputCount);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.quenchFluid);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeVarInt(recipe.ticks);
            writeOptionalFluidTag(buf, recipe.inputFluidTag);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
