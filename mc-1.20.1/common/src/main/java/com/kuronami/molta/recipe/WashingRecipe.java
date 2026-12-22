package com.kuronami.molta.recipe;

import com.google.gson.JsonObject;
import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.registry.ModRecipeTypes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

public class WashingRecipe implements Recipe<WashingRecipeInput> {
    private ResourceLocation id = new ResourceLocation(Molta.MODID, "washing/unbound");
    private final Ingredient input;
    private final ItemStack primaryOutput;
    private final ItemStack bonusPrimaryNugget;
    private final float bonusPrimaryChance;
    private final ItemStack bonusByproductNugget;
    private final float bonusByproductChance;
    private final int waterMb;
    private final int ticks;

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this.input = input == null ? Ingredient.EMPTY : input;
        this.primaryOutput = primaryOutput == null ? ItemStack.EMPTY : primaryOutput;
        this.bonusPrimaryNugget = bonusPrimaryNugget == null ? ItemStack.EMPTY : bonusPrimaryNugget;
        this.bonusPrimaryChance = Math.max(0.0F, Math.min(1.0F, bonusPrimaryChance));
        this.bonusByproductNugget = bonusByproductNugget == null ? ItemStack.EMPTY : bonusByproductNugget;
        this.bonusByproductChance = Math.max(0.0F, Math.min(1.0F, bonusByproductChance));
        this.waterMb = Math.max(0, waterMb);
        this.ticks = Math.max(1, ticks);
    }

    public WashingRecipe(Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, 1000, 100);
    }

    public WashingRecipe(ResourceLocation id, Ingredient input, ItemStack primaryOutput, ItemStack bonusPrimaryNugget,
            float bonusPrimaryChance, ItemStack bonusByproductNugget, float bonusByproductChance,
            int waterMb, int ticks) {
        this(input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                bonusByproductNugget, bonusByproductChance, waterMb, ticks);
        if (id != null) {
            this.id = id;
        }
    }

    @Override
    public boolean matches(WashingRecipeInput input, Level level) {
        ItemStack stack = input.item();
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(WashingRecipeInput input, RegistryAccess registries) {
        return primaryOutput.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return primaryOutput;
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
        return primaryOutput;
    }

    public ItemStack getBonusPrimaryNugget() {
        return bonusPrimaryNugget;
    }

    public float getBonusPrimaryChance() {
        return bonusPrimaryChance;
    }

    public ItemStack getBonusByproductNugget() {
        return bonusByproductNugget;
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

    public static class Serializer implements RecipeSerializer<WashingRecipe> {

        @Override
        public WashingRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Ingredient input = MoltaRecipeJsonHelper.ingredient(json, "input");
            ItemStack primaryOutput = MoltaRecipeJsonHelper.itemStack(json, "primary_output");
            ItemStack bonusPrimaryNugget = MoltaRecipeJsonHelper.itemStack(json, "bonus_primary_nugget");
            float bonusPrimaryChance = MoltaRecipeJsonHelper.getFloat(json, "bonus_primary_chance", 0.0F);
            ItemStack bonusByproductNugget = MoltaRecipeJsonHelper.itemStack(json, "bonus_byproduct_nugget");
            float bonusByproductChance = MoltaRecipeJsonHelper.getFloat(json, "bonus_byproduct_chance", 0.0F);
            int waterMb = MoltaRecipeJsonHelper.getInt(json, "water_mb", 1000);
            int ticks = MoltaRecipeJsonHelper.getInt(json, "ticks", 100);
            return new WashingRecipe(recipeId, input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                    bonusByproductNugget, bonusByproductChance, waterMb, ticks);
        }

        @Override
        public @Nullable WashingRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            Ingredient input = MoltaRecipeJsonHelper.readIngredient(buf);
            ItemStack primaryOutput = MoltaRecipeJsonHelper.readItemStack(buf);
            ItemStack bonusPrimaryNugget = MoltaRecipeJsonHelper.readItemStack(buf);
            float bonusPrimaryChance = buf.readFloat();
            ItemStack bonusByproductNugget = MoltaRecipeJsonHelper.readItemStack(buf);
            float bonusByproductChance = buf.readFloat();
            int waterMb = buf.readVarInt();
            int ticks = buf.readVarInt();
            return new WashingRecipe(recipeId, input, primaryOutput, bonusPrimaryNugget, bonusPrimaryChance,
                    bonusByproductNugget, bonusByproductChance, waterMb, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WashingRecipe recipe) {
            MoltaRecipeJsonHelper.writeIngredient(buf, recipe.input);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.primaryOutput);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.bonusPrimaryNugget);
            buf.writeFloat(recipe.bonusPrimaryChance);
            MoltaRecipeJsonHelper.writeItemStack(buf, recipe.bonusByproductNugget);
            buf.writeFloat(recipe.bonusByproductChance);
            buf.writeVarInt(recipe.waterMb);
            buf.writeVarInt(recipe.ticks);
        }
    }
}
