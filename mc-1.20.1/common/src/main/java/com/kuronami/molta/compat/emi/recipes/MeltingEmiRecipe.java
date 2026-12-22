package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.MeltingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;

public class MeltingEmiRecipe extends MoltaEmiRecipe {
    private final MeltingRecipe recipe;

    public MeltingEmiRecipe(MeltingRecipe recipe) {
        super(MoltaCategories.MELTING, emiId("melting", recipe.getId()), CARD_W, CARD_H);
        this.recipe = recipe;
        inputs.add(ing(recipe.getInput()));
        outputs.add(fluid(recipe.getOutput()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput()), 24, 17);
        int amount = recipe.getOutput().getAmount();
        tank(widgets, fluid(recipe.getOutput()), 98, 6, amount);
        text(widgets, String.valueOf(amount), 118, 22);
        arrow(widgets, 57, 17);
        footer(widgets, 24, false, recipe.getTicks(), true);
    }
}
