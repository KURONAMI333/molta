package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.CoreForgingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

public class CoreForgingCategory extends AbstractRecipeCategory<CoreForgingRecipe> {
    private static final int[] INPUT_X = {10, 28, 46};

    private final MoltaJeiCard card;

    public CoreForgingCategory(RecipeType<CoreForgingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CoreForgingRecipe recipe,
            IFocusGroup focuses) {
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int i = 0; i < INPUT_X.length; i++) {
            var slot = card.itemFrame(builder.addInputSlot(INPUT_X[i], 17));
            if (i < ingredients.size()) {
                slot.addIngredients(ingredients.get(i));
            }
        }
        card.itemFrame(builder.addOutputSlot(108, 17)).addItemStack(recipe.result().copy());
    }

    @Override
    public void draw(CoreForgingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 73, 17);
        card.drawForgeFooter(guiGraphics, recipe.steamPerTick(), recipe.durationTicks(), recipe.minTempK());
    }
}
