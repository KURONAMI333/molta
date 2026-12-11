package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.SteamSmeltingRecipe;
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

public class SteamSmeltingCategory extends AbstractRecipeCategory<RecipeHolder<SteamSmeltingRecipe>> {
    private final IDrawableStatic arrow;
    private final IDrawableStatic plus;

    public SteamSmeltingCategory(RecipeType<RecipeHolder<SteamSmeltingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow, IDrawableStatic plus) {
        super(recipeType, title, icon, 150, 44);
        this.arrow = arrow;
        this.plus = plus;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SteamSmeltingRecipe> recipeHolder,
            IFocusGroup focuses) {
        SteamSmeltingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(6, 12).addIngredients(recipe.getPrimaryIngredient());
        if (recipe.getSecondaryCount() > 0) {
            builder.addInputSlot(48, 12).addIngredients(recipe.getSecondaryIngredient());
        }
        builder.addOutputSlot(116, 12).addItemStack(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<SteamSmeltingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        SteamSmeltingRecipe recipe = recipeHolder.value();
        if (recipe.getSecondaryCount() > 0) {
            plus.draw(guiGraphics, 30, 16);
        }
        arrow.draw(guiGraphics, 82, 14);
        var font = Minecraft.getInstance().font;
        if (recipe.getPrimaryCount() > 1) {
            guiGraphics.drawString(font, "x" + recipe.getPrimaryCount(), 8, 32, 0xFF404040, false);
        }
        if (recipe.getSecondaryCount() > 1) {
            guiGraphics.drawString(font, "x" + recipe.getSecondaryCount(), 50, 32, 0xFF404040, false);
        }
    }
}
