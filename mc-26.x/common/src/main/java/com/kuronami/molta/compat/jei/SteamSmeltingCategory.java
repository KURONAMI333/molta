package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.SteamSmeltingRecipe;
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

public class SteamSmeltingCategory extends AbstractRecipeCategory<RecipeHolder<SteamSmeltingRecipe>> {
    private final MoltaJeiCard card;

    public SteamSmeltingCategory(IRecipeType<RecipeHolder<SteamSmeltingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SteamSmeltingRecipe> recipeHolder,
            IFocusGroup focuses) {
        SteamSmeltingRecipe recipe = recipeHolder.value();
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(12, 17)),
                recipe.getPrimaryIngredient(), recipe.getPrimaryCount());
        if (recipe.getSecondaryCount() > 0) {
            MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(50, 17)),
                    recipe.getSecondaryIngredient(), recipe.getSecondaryCount());
        }
        card.itemFrame(builder.addOutputSlot(116, 17)).add(recipe.getResult().copy());
    }

    @Override
    public void draw(RecipeHolder<SteamSmeltingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        SteamSmeltingRecipe recipe = recipeHolder.value();
        if (recipe.getSecondaryCount() > 0) {
            card.drawPlus(guiGraphics, 32, 19);
        }
        card.drawArrow(guiGraphics, 79, 17);
        card.drawPressureRequirement(guiGraphics, recipe.minBar(), recipe.maxBar());
        card.drawFooter(guiGraphics, 12, false, recipe.getTicks(), false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<SteamSmeltingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, false, false, mouseX, mouseY);
    }
}
