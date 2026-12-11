package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.DistillingRecipe;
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

public class DistillingCategory extends AbstractRecipeCategory<RecipeHolder<DistillingRecipe>> {
    private final IDrawableStatic arrow;

    public DistillingCategory(RecipeType<RecipeHolder<DistillingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 130, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<DistillingRecipe> recipeHolder,
            IFocusGroup focuses) {
        DistillingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(4, 8).addIngredients(recipe.getInputA());
        if (recipe.getInputBCount() > 0) {
            builder.addInputSlot(4, 30).addIngredients(recipe.getInputB());
        }
        var inputFluid = recipe.getInputFluid();
        if (!inputFluid.isEmpty()) {
            builder.addInputSlot(28, 18).setFluidRenderer(4000L, true, 16, 16)
                    .addFluidStack(inputFluid.getFluid(), inputFluid.getAmount());
        }
        var output = recipe.getOutputFluid();
        builder.addOutputSlot(96, 18).setFluidRenderer(4000L, true, 16, 16)
                .addFluidStack(output.getFluid(), output.getAmount());
    }

    @Override
    public void draw(RecipeHolder<DistillingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        DistillingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 60, 20);
        var font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, String.valueOf(recipe.getInputACount()), 24, 12, 0xFF404040, false);
        if (recipe.getInputBCount() > 0) {
            guiGraphics.drawString(font, String.valueOf(recipe.getInputBCount()), 24, 34, 0xFF404040, false);
        }
        guiGraphics.drawString(font, String.valueOf(recipe.getInputFluid().getAmount()), 50, 22, 0xFF404040, false);
        guiGraphics.drawString(font, String.valueOf(recipe.getOutputFluid().getAmount()), 98, 40, 0xFF404040, false);
    }
}
