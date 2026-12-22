package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.MeltingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class MeltingCategory extends AbstractRecipeCategory<MeltingRecipe> {
    private final MoltaJeiCard card;

    public MeltingCategory(RecipeType<MeltingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MeltingRecipe recipe,
            IFocusGroup focuses) {
        card.itemFrame(builder.addInputSlot(24, 17)).addIngredients(recipe.getInput());
        var output = recipe.getOutput();
        long outputAmount = MoltaJeiCard.toJeiFluidAmount(output.getAmount());
        card.tankFrame(builder.addOutputSlot(98, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(output.getAmount()), true, 16, 40)
                .addFluidStack(output.getFluid(), outputAmount);
    }

    @Override
    public void draw(MeltingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 57, 17);
        MoltaJeiCard.text(guiGraphics, String.valueOf(recipe.getOutput().getAmount()), 118, 22);
        card.drawFooter(guiGraphics, 24, false, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, MeltingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
    }
}
