package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class SteamSmeltingCategory extends AbstractRecipeCategory<SteamSmeltingRecipe> {
    private final MoltaJeiCard card;

    public SteamSmeltingCategory(RecipeType<SteamSmeltingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SteamSmeltingRecipe recipe,
            IFocusGroup focuses) {
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(12, 17)),
                recipe.getPrimaryIngredient(), recipe.getPrimaryCount());
        if (recipe.getSecondaryCount() > 0) {
            MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(50, 17)),
                    recipe.getSecondaryIngredient(), recipe.getSecondaryCount());
        }
        card.itemFrame(builder.addOutputSlot(116, 17)).addItemStack(recipe.getResult().copy());
    }

    @Override
    public void draw(SteamSmeltingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        if (recipe.getSecondaryCount() > 0) {
            card.drawPlus(guiGraphics, 32, 19);
        }
        card.drawArrow(guiGraphics, 79, 17);
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 12, false, recipe.getTicks(), false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, SteamSmeltingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, false, false, mouseX, mouseY);
    }
}
