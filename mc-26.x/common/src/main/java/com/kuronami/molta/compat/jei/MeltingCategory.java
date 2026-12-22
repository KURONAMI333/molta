package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.MeltingRecipe;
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

public class MeltingCategory extends AbstractRecipeCategory<RecipeHolder<MeltingRecipe>> {
    private final MoltaJeiCard card;

    public MeltingCategory(IRecipeType<RecipeHolder<MeltingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MeltingRecipe> recipeHolder,
            IFocusGroup focuses) {
        MeltingRecipe recipe = recipeHolder.value();
        card.itemFrame(builder.addInputSlot(24, 17)).add(recipe.getInput());
        var output = recipe.getOutput();
        long outputAmount = MoltaJeiCard.toJeiFluidAmount(output.getAmount());
        card.tankFrame(builder.addOutputSlot(98, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(output.getAmount()), true, 16, 40)
                .add(output.getFluid(), outputAmount);
    }

    @Override
    public void draw(RecipeHolder<MeltingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        MeltingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 57, 17);
        MoltaJeiCard.text(guiGraphics, String.valueOf(recipe.getOutput().getAmount()), 118, 22);
        card.drawFooter(guiGraphics, 24, false, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<MeltingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
    }
}
