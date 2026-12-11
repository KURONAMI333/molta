package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.CrushingRecipe;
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

public class CrushingCategory extends AbstractRecipeCategory<RecipeHolder<CrushingRecipe>> {
    private final IDrawableStatic arrow;

    public CrushingCategory(RecipeType<RecipeHolder<CrushingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CrushingRecipe> recipeHolder,
            IFocusGroup focuses) {
        CrushingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(16, 18).addIngredients(recipe.getInput());
        builder.addOutputSlot(82, 8).addItemStack(recipe.getPrimaryOutput().copy());
        if (!recipe.getSecondaryOutput().isEmpty()) {
            builder.addOutputSlot(82, 28).addItemStack(recipe.getSecondaryOutput().copy());
        }
    }

    @Override
    public void draw(RecipeHolder<CrushingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        CrushingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 42, 20);
        if (!recipe.getSecondaryOutput().isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            String chance = Math.round(recipe.getSecondaryChance() * 100.0F) + "%";
            guiGraphics.drawString(Minecraft.getInstance().font, chance, 84, 46, 0xFF404040, false);
        }
    }
}
