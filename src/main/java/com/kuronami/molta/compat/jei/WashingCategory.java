package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.WashingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

public class WashingCategory extends AbstractRecipeCategory<RecipeHolder<WashingRecipe>> {
    private final IDrawableStatic arrow;

    public WashingCategory(RecipeType<RecipeHolder<WashingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 66);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<WashingRecipe> recipeHolder,
            IFocusGroup focuses) {
        WashingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(16, 24).addIngredients(recipe.getInput());
        builder.addOutputSlot(82, 4).addItemStack(recipe.getPrimaryOutput().copy());
        if (!recipe.getBonusPrimaryNugget().isEmpty()) {
            builder.addOutputSlot(82, 24).addItemStack(recipe.getBonusPrimaryNugget().copy());
        }
        if (!recipe.getBonusByproductNugget().isEmpty()) {
            builder.addOutputSlot(102, 24).addItemStack(recipe.getBonusByproductNugget().copy());
        }
    }

    @Override
    public void draw(RecipeHolder<WashingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        WashingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 42, 25);
        if (!recipe.getBonusPrimaryNugget().isEmpty() && recipe.getBonusPrimaryChance() > 0.0F) {
            String chance = Math.round(recipe.getBonusPrimaryChance() * 100.0F) + "%";
            guiGraphics.drawString(Minecraft.getInstance().font, chance, 84, 42, 0xFF404040, false);
        }
        if (!recipe.getBonusByproductNugget().isEmpty() && recipe.getBonusByproductChance() > 0.0F) {
            String chance = Math.round(recipe.getBonusByproductChance() * 100.0F) + "%";
            guiGraphics.drawString(Minecraft.getInstance().font, chance, 104, 42, 0xFF404040, false);
        }
    }
}
