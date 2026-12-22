package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.SawingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class SawingCategory extends AbstractRecipeCategory<SawingRecipe> {
    private final MoltaJeiCard card;

    public SawingCategory(RecipeType<SawingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SawingRecipe recipe,
            IFocusGroup focuses) {
        card.itemFrame(builder.addInputSlot(22, 17)).addIngredients(recipe.getInput());
        card.itemFrame(builder.addOutputSlot(96, 7)).addItemStack(recipe.getOutput().copy());
        if (!recipe.getSecondaryOutput().isEmpty()) {
            card.itemFrame(builder.addOutputSlot(96, 28)).addItemStack(recipe.getSecondaryOutput().copy());
        }
    }

    @Override
    public void draw(SawingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 55, 17);
        if (!recipe.getSecondaryOutput().isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            MoltaJeiCard.text(guiGraphics, MoltaJeiCard.chanceText(recipe.getSecondaryChance()), 118, 32);
        }
        card.drawFooter(guiGraphics, 12, false, recipe.getTicks(), false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, SawingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, false, false, mouseX, mouseY);
    }
}
