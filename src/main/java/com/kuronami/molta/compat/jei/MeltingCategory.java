package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.MeltingRecipe;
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

public class MeltingCategory extends AbstractRecipeCategory<RecipeHolder<MeltingRecipe>> {
    private final IDrawableStatic arrow;

    public MeltingCategory(RecipeType<RecipeHolder<MeltingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MeltingRecipe> recipeHolder,
            IFocusGroup focuses) {
        MeltingRecipe recipe = recipeHolder.value();
        builder.addInputSlot(16, 18).addIngredients(recipe.getInput());
        var output = recipe.getOutput();
        builder.addOutputSlot(82, 8)
                .setFluidRenderer(4000L, true, 16, 16)
                .addFluidStack(output.getFluid(), output.getAmount());
    }

    @Override
    public void draw(RecipeHolder<MeltingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        arrow.draw(guiGraphics, 42, 20);
        String amount = String.valueOf(recipeHolder.value().getOutput().getAmount());
        guiGraphics.drawString(Minecraft.getInstance().font, amount, 84, 46, 0xFF404040, false);
    }
}
