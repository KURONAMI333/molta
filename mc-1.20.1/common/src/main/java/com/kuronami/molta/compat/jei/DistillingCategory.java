package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.DistillingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class DistillingCategory extends AbstractRecipeCategory<DistillingRecipe> {
    private final MoltaJeiCard card;

    public DistillingCategory(RecipeType<DistillingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, DistillingRecipe recipe,
            IFocusGroup focuses) {
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(8, 7)),
                recipe.getInputA(), recipe.getInputACount());
        if (recipe.getInputBCount() > 0) {
            MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(8, 28)),
                    recipe.getInputB(), recipe.getInputBCount());
        }
        var inputFluid = recipe.getInputFluid();
        if (!inputFluid.isEmpty()) {
            long inputAmount = MoltaJeiCard.toJeiFluidAmount(inputFluid.getAmount());
            card.tankFrame(builder.addInputSlot(34, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(inputFluid.getAmount()), true, 16, 40)
                    .addFluidStack(inputFluid.getFluid(), inputAmount);
        }
        var output = recipe.getOutputFluid();
        if (!output.isEmpty()) {
            long outputAmount = MoltaJeiCard.toJeiFluidAmount(output.getAmount());
            card.tankFrame(builder.addOutputSlot(98, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(output.getAmount()), true, 16, 40)
                    .addFluidStack(output.getFluid(), outputAmount);
        }
        var result = recipe.getResult();
        if (!result.isEmpty()) {
            builder.addOutputSlot(98, 28).addItemStack(result);
        }
    }

    @Override
    public void draw(DistillingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 62, 17);
        if (!recipe.getOutputFluid().isEmpty()) {
            MoltaJeiCard.text(guiGraphics, String.valueOf(recipe.getOutputFluid().getAmount()), 118, 22);
        }
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 48, true, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, DistillingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, true, mouseX, mouseY);
    }
}
