package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

public class CoreForgingEmiRecipe extends MoltaEmiRecipe {
    private static final int[] INPUT_X = {10, 28, 46};

    private final CoreForgingRecipe recipe;

    public CoreForgingEmiRecipe(RecipeHolder<CoreForgingRecipe> holder) {
        super(MoltaCategories.CORE_FORGING, emiId("core_forging", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        for (Ingredient ingredient : recipe.getIngredients()) {
            inputs.add(ing(ingredient));
        }
        outputs.add(stack(recipe.result()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        var ingredients = recipe.getIngredients();
        for (int i = 0; i < INPUT_X.length && i < ingredients.size(); i++) {
            slot(widgets, ing(ingredients.get(i)), INPUT_X[i], 17);
        }
        slot(widgets, stack(recipe.result()), 108, 17);
        arrow(widgets, 66, 17);

        widgets.addTexture(CARD_TEXTURE, 6, 54, 10, 10, 12, 72);
        text(widgets, recipe.steamPerTick() + " mB/t", 18, 55);
        widgets.addTexture(CARD_TEXTURE, 74, 54, 10, 10, 24, 72);
        text(widgets, formatTicks(recipe.durationTicks()), 86, 55);
        text(widgets, recipe.minTempK() + " K", 116, 55);
    }
}
