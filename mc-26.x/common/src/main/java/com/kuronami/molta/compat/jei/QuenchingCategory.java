package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.QuenchingRecipe;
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

public class QuenchingCategory extends AbstractRecipeCategory<RecipeHolder<QuenchingRecipe>> {
    private final MoltaJeiCard card;

    public QuenchingCategory(IRecipeType<RecipeHolder<QuenchingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<QuenchingRecipe> recipeHolder,
            IFocusGroup focuses) {
        QuenchingRecipe recipe = recipeHolder.value();
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(12, 17)),
                recipe.getInput(), recipe.getInputCount());
        var quench = recipe.getQuenchFluid();
        if (!quench.isEmpty()) {
            long quenchAmount = MoltaJeiCard.toJeiFluidAmount(quench.getAmount());
            card.tankFrame(builder.addInputSlot(38, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(quench.getAmount()), true, 16, 40)
                    .add(quench.getFluid(), quenchAmount);
        }
        card.itemFrame(builder.addOutputSlot(108, 17)).add(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<QuenchingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        QuenchingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 69, 17);
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 32, true, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<QuenchingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, true, mouseX, mouseY);
    }
}
