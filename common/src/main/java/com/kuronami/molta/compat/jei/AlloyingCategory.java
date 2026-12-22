package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.AlloyingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

public class AlloyingCategory extends AbstractRecipeCategory<RecipeHolder<AlloyingRecipe>> {
    private final MoltaJeiCard card;

    public AlloyingCategory(RecipeType<RecipeHolder<AlloyingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<AlloyingRecipe> recipeHolder,
            IFocusGroup focuses) {
        AlloyingRecipe recipe = recipeHolder.value();
        long amountA = MoltaJeiCard.toJeiFluidAmount(recipe.getAmountA());
        long amountB = MoltaJeiCard.toJeiFluidAmount(recipe.getAmountB());
        var inputA = card.tankFrame(builder.addInputSlot(12, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(recipe.getAmountA()), true, 16, 40);
        FluidTagResolver.resolve(recipe.getInputA()).forEach(
                fluid -> inputA.addFluidStack(fluid, amountA));
        var inputB = card.tankFrame(builder.addInputSlot(36, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(recipe.getAmountB()), true, 16, 40);
        FluidTagResolver.resolve(recipe.getInputB()).forEach(
                fluid -> inputB.addFluidStack(fluid, amountB));
        var output = recipe.getOutput();
        long outputAmount = MoltaJeiCard.toJeiFluidAmount(output.getAmount());
        card.tankFrame(builder.addOutputSlot(98, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(output.getAmount()), true, 16, 40)
                .addFluidStack(output.getFluid(), outputAmount);
    }

    @Override
    public void draw(RecipeHolder<AlloyingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        AlloyingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 63, 17);
        MoltaJeiCard.text(guiGraphics, String.valueOf(recipe.getOutput().getAmount()), 118, 22);
        card.drawFooter(guiGraphics, 16, false, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<AlloyingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
    }
}
