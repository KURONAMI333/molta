package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.AlloyingRecipe;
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

public class AlloyingCategory extends AbstractRecipeCategory<RecipeHolder<AlloyingRecipe>> {
    private final IDrawableStatic arrow;

    public AlloyingCategory(RecipeType<RecipeHolder<AlloyingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<AlloyingRecipe> recipeHolder,
            IFocusGroup focuses) {
        AlloyingRecipe recipe = recipeHolder.value();
        var inputA = builder.addInputSlot(10, 8).setFluidRenderer(4000L, true, 16, 16);
        FluidTagResolver.resolve(recipe.getInputA()).forEach(
                fluid -> inputA.addFluidStack(fluid, recipe.getAmountA()));
        var inputB = builder.addInputSlot(10, 30).setFluidRenderer(4000L, true, 16, 16);
        FluidTagResolver.resolve(recipe.getInputB()).forEach(
                fluid -> inputB.addFluidStack(fluid, recipe.getAmountB()));
        var output = recipe.getOutput();
        builder.addOutputSlot(82, 18)
                .setFluidRenderer(4000L, true, 16, 16)
                .addFluidStack(output.getFluid(), output.getAmount());
    }

    @Override
    public void draw(RecipeHolder<AlloyingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        AlloyingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 42, 20);
        var font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, String.valueOf(recipe.getAmountA()), 32, 22, 0xFF404040, false);
        guiGraphics.drawString(font, String.valueOf(recipe.getAmountB()), 32, 44, 0xFF404040, false);
        guiGraphics.drawString(font, String.valueOf(recipe.getOutput().getAmount()), 84, 40, 0xFF404040, false);
    }
}
