package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.QuenchingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class QuenchingCategory extends AbstractRecipeCategory<QuenchingRecipe> {
    private final MoltaJeiCard card;

    public QuenchingCategory(RecipeType<QuenchingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, QuenchingRecipe recipe,
            IFocusGroup focuses) {
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(12, 17)),
                recipe.getInput(), recipe.getInputCount());
        var quench = recipe.getQuenchFluid();
        if (!quench.isEmpty()) {
            long quenchAmount = MoltaJeiCard.toJeiFluidAmount(quench.getAmount());
            card.tankFrame(builder.addInputSlot(38, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(quench.getAmount()), true, 16, 40)
                    .addFluidStack(quench.getFluid(), quenchAmount);
        }
        card.itemFrame(builder.addOutputSlot(108, 17)).addItemStack(recipe.getResult().copy());
    }

    @Override
    public void draw(QuenchingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 69, 17);
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 32, true, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, QuenchingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, true, mouseX, mouseY);
    }
}
