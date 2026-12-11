package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.QuenchingRecipe;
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

public class QuenchingCategory extends AbstractRecipeCategory<RecipeHolder<QuenchingRecipe>> {
    private final IDrawableStatic arrow;

    public QuenchingCategory(RecipeType<RecipeHolder<QuenchingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<QuenchingRecipe> recipeHolder,
            IFocusGroup focuses) {
        QuenchingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(10, 18).addIngredients(recipe.getInput());
        var quench = recipe.getQuenchFluid();
        if (!quench.isEmpty()) {
            builder.addInputSlot(34, 18).setFluidRenderer(4000L, true, 16, 16)
                    .addFluidStack(quench.getFluid(), quench.getAmount());
        }
        builder.addOutputSlot(82, 18).addItemStack(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<QuenchingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        QuenchingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 56, 20);
        var font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, String.valueOf(recipe.getQuenchFluid().getAmount()), 36, 40, 0xFF404040, false);
    }
}
