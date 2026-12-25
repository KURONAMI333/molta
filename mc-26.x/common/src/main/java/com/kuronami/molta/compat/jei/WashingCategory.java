package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.WashingRecipe;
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
import net.minecraft.world.level.material.Fluids;

public class WashingCategory extends AbstractRecipeCategory<RecipeHolder<WashingRecipe>> {
    private final MoltaJeiCard card;

    public WashingCategory(IRecipeType<RecipeHolder<WashingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<WashingRecipe> recipeHolder,
            IFocusGroup focuses) {
        WashingRecipe recipe = recipeHolder.value();
        if (recipe.getWaterMb() > 0) {
            long waterAmount = MoltaJeiCard.toJeiFluidAmount(recipe.getWaterMb());
            card.tankFrame(builder.addInputSlot(8, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(recipe.getWaterMb()), true, 16, 40)
                    .add(Fluids.WATER, waterAmount);
        }
        card.itemFrame(builder.addInputSlot(32, 17)).add(recipe.getInput());
        card.itemFrame(builder.addOutputSlot(86, 10)).add(recipe.getPrimaryOutput().copy());
        if (!recipe.getBonusPrimaryNugget().isEmpty()) {
            card.itemFrame(builder.addOutputSlot(106, 10)).add(recipe.getBonusPrimaryNugget().copy());
        }
        if (!recipe.getBonusByproductNugget().isEmpty()) {
            card.itemFrame(builder.addOutputSlot(126, 10)).add(recipe.getBonusByproductNugget().copy());
        }
    }

    @Override
    public void draw(RecipeHolder<WashingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        WashingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 55, 17);
        if (!recipe.getBonusPrimaryNugget().isEmpty() && recipe.getBonusPrimaryChance() > 0.0F) {
            MoltaJeiCard.text(guiGraphics, MoltaJeiCard.chanceText(recipe.getBonusPrimaryChance()), 106, 30);
        }
        if (!recipe.getBonusByproductNugget().isEmpty() && recipe.getBonusByproductChance() > 0.0F) {
            MoltaJeiCard.text(guiGraphics, MoltaJeiCard.chanceText(recipe.getBonusByproductChance()), 124, 30);
        }
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 20, false, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<WashingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
    }
}
