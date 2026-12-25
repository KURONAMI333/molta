package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.RollingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

public class RollingCategory extends AbstractRecipeCategory<RecipeHolder<RollingRecipe>> {
    private final MoltaJeiCard card;

    public RollingCategory(IRecipeType<RecipeHolder<RollingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RollingRecipe> recipeHolder,
            IFocusGroup focuses) {
        RollingRecipe recipe = recipeHolder.value();
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(26, 17)),
                recipe.getInput(), recipe.getInputCount());
        card.itemFrame(builder.addOutputSlot(102, 17)).add(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<RollingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        RollingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 60, 17);
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 8, false, recipe.getTicks(), false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<RollingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, false, false, mouseX, mouseY);
    }
}
