package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.RollingRecipe;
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

public class RollingCategory extends AbstractRecipeCategory<RecipeHolder<RollingRecipe>> {
    private final IDrawableStatic arrow;

    public RollingCategory(RecipeType<RecipeHolder<RollingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 104, 40);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RollingRecipe> recipeHolder,
            IFocusGroup focuses) {
        RollingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(14, 10).addIngredients(recipe.getInput());
        builder.addOutputSlot(68, 10).addItemStack(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<RollingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        RollingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 40, 12);
        if (recipe.getInputCount() > 1) {
            guiGraphics.drawString(Minecraft.getInstance().font, "x" + recipe.getInputCount(),
                    16, 30, 0xFF404040, false);
        }
    }
}
