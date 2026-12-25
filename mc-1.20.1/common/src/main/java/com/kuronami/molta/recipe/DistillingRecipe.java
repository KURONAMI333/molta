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
 * Distillation alembic recipe: two item inputs (the second may be absent)
 * plus a fluid tank input produce a fluid tank output, an item output, or
 * both. The alembic itself consumes superheated steam while working.
 */
public class DistillingRecipe implements Recipe<DistillingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "distilling/unbound");
    private final Ingredient inputA;
    private final int inputACount;
    private final Ingredient inputB;
    private final int inputBCount;
    private final MoltaFluidStack inputFluid;
    private final MoltaFluidStack outputFluid;
    private final ItemStack result;
    private final int ticks;
    private final Optional<TagKey<Fluid>> inputFluidTag;
    private final float minBar;
    private final float maxBar;

    public DistillingRecipe(Ingredient inputA, int inputACount, Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks) {
        this(inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, result, ticks,
                Optional.empty(), 0.0F, 0.0F);
    }

    public DistillingRecipe(Ingredient inputA, int inputACount, Ingredient inputB, int inputBCount,
            MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this.inputA = inputA == null ? Ingredient.EMPTY : inputA;
        this.inputACount = Math.max(0, inputACount);
        this.inputB = inputB == null ? Ingredient.EMPTY : inputB;
        this.inputBCount = Math.max(0, inputBCount);
        this.inputFluid = inputFluid == null ? MoltaFluidStack.EMPTY : inputFluid.copy();
        this.outputFluid = outputFluid == null ? MoltaFluidStack.EMPTY : outputFluid.copy();
        this.result = result == null ? ItemStack.EMPTY : result.copy();
        this.ticks = Math.max(1, ticks);
        this.inputFluidTag = inputFluidTag == null ? Optional.empty() : inputFluidTag;
        this.minBar = Math.max(0.0F, minBar);
        this.maxBar = Math.max(0.0F, maxBar);
    }

    public DistillingRecipe(ResourceLocation id, Ingredient inputA, int inputACount, Ingredient inputB,
            int inputBCount, MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks) {
        this(id, inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, result, ticks,
                Optional.empty(), 0.0F, 0.0F);
    }

    public DistillingRecipe(ResourceLocation id, Ingredient inputA, int inputACount, Ingredient inputB,
            int inputBCount, MoltaFluidStack inputFluid, MoltaFluidStack outputFluid, ItemStack result, int ticks,
            Optional<TagKey<Fluid>> inputFluidTag, float minBar, float maxBar) {
        this(inputA, inputACount, inputB, inputBCount, inputFluid, outputFluid, result, ticks,
                inputFluidTag, minBar, maxBar);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(DistillingRecipeInput input, Level level) {
        ItemStack a = input.itemA();
        if (a.isEmpty() || a.getCount() < inputACount || !inputA.test(a)) {
            return false;
        }
        if (inputBCount > 0) {
            ItemStack b = input.itemB();
            if (b.isEmpty() || b.getCount() < inputBCount || !inputB.test(b)) {
                return false;
            }
        }
        MoltaFluidStack fluid = input.fluid();
        if (fluid.isEmpty() || inputFluid.isEmpty()) {
            return false;
        }
        boolean fluidMatches = inputFluidTag.isPresent()
                ? fluid.is(inputFluidTag.get())
                : fluid.getFluid() == inputFluid.getFluid();
        return fluidMatches && fluid.getAmount() >= inputFluid.getAmount();
    }

    @Override
    public ItemStack assemble(DistillingRecipeInput input, RegistryAccess registries) {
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
        list.add(inputA);
        list.add(inputB);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.DISTILLING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.DISTILLING.get();
    }

    public Ingredient getInputA() {
        return inputA;
    }

    public int getInputACount() {
        return inputACount;
    }

    public Ingredient getInputB() {
        return inputB;
    }

    public int getInputBCount() {
        return inputBCount;
    }

    public MoltaFluidStack getInputFluid() {
        return inputFluid.copy();
    }

    public MoltaFluidStack getOutputFluid() {
        return outputFluid.copy();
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

    public static class Serializer implements RecipeSerializer<DistillingRecipe> {

        @Override
        public DistillingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient inputA = MoltaRecipeJsonHelper.ingredient(json, "input_a");
            int inputACount = MoltaRecipeJsonHelper.getInt(json, "input_a_count", 1);
            Ingredient inputB = MoltaRecipeJsonHelper.ingredient(json, "input_b");
            int inputBCount = MoltaRecipeJsonHelper.getInt(json, "input_b_count", 0);
            MoltaFluidStack inputFluid = MoltaRecipeJsonHelper.fluidStack(json, "input_fluid");
            MoltaFluidStack outputFluid = MoltaRecipeJsonHelper.fluidStack(json, "output_fluid");
            ItemStack result = MoltaRecipeJsonHelper.itemStack(json, "result_item");
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 120);
            Optional<TagKey<Fluid>> inputFluidTag = optionalFluidTag(json, "input_fluid_tag");
            float minBar = MoltaRecipeJsonHelper.getFloat(json, "min_bar", 0.0F);
            float maxBar = MoltaRecipeJsonHelper.getFloat(json, "max_bar", 0.0F);
            return new DistillingRecipe(recipeId, inputA, inputACount, inputB, inputBCount,
                    inputFluid, outputFluid, result, ticks, inputFluidTag, minBar, maxBar);
        }

        @Override
        public @Nullable DistillingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient inputA = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputACount = buf.readVarInt();
            Ingredient inputB = MoltaRecipeJsonHelper.readIngredient(buf);
            int inputBCount = buf.readVarInt();
            MoltaFluidStack inputFluid = MoltaRecipeJsonHelper.readFluidStack(buf);
            MoltaFluidStack outputFluid = MoltaRecipeJsonHelper.readFluidStack(buf);
            ItemStack result = MoltaRecipeJsonHelper.readItemStack(buf);
            int ticks = buf.readVarInt();
            Optional<TagKey<Fluid>> inputFluidTag = readOptionalFluidTag(buf);
            float minBar = buf.readFloat();
            float maxBar = buf.readFloat();
            return new DistillingRecipe(recipeId, inputA, inputACount, inputB, inputBCount,
                    inputFluid, outputFluid, result, ticks, inputFluidTag, minBar, maxBar);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, DistillingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.inputA);
            buf.writeVarInt(recipe.inputACount);
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.inputB);
            buf.writeVarInt(recipe.inputBCount);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.inputFluid);
            MoltaRecipeJsonHelper.writeFluidStack(buf, recipe.outputFluid);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.result);
            buf.writeVarInt(recipe.ticks);
            writeOptionalFluidTag(buf, recipe.inputFluidTag);
            buf.writeFloat(recipe.minBar);
            buf.writeFloat(recipe.maxBar);
        }
    }
}
