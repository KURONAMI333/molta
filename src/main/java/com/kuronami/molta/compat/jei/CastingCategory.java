package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.CastingRecipe;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

public class CastingCategory extends AbstractRecipeCategory<RecipeHolder<CastingRecipe>> {
    private final IDrawableStatic arrow;

    public CastingCategory(RecipeType<RecipeHolder<CastingRecipe>> recipeType, Component title,
            IDrawable icon, IDrawableStatic arrow) {
        super(recipeType, title, icon, 118, 54);
        this.arrow = arrow;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CastingRecipe> recipeHolder,
            IFocusGroup focuses) {
        CastingRecipe recipe = recipeHolder.value();
        var fluidSlot = builder.addInputSlot(10, 18).setFluidRenderer(4000L, true, 16, 16);
        FluidTagResolver.resolve(recipe.getFluid()).forEach(
                fluid -> fluidSlot.addFluidStack(fluid, recipe.getAmount()));
        builder.addInputSlot(40, 18).addIngredients(recipe.getCast());
        var outputSlot = builder.addOutputSlot(90, 18);
        if (recipe.getResultTag().isPresent()) {
            outputSlot.addIngredients(Ingredient.of(recipe.getResultTag().get()));
        } else {
            outputSlot.addItemStack(recipe.getResult().copy());
        }
    }

    @Override
    public void draw(RecipeHolder<CastingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        CastingRecipe recipe = recipeHolder.value();
        arrow.draw(guiGraphics, 64, 20);
        guiGraphics.drawString(Minecraft.getInstance().font, String.valueOf(recipe.getAmount()),
                12, 40, 0xFF404040, false);
    }
}
