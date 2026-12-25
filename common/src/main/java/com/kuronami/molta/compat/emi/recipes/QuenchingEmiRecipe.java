package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.QuenchingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class QuenchingEmiRecipe extends MoltaEmiRecipe {
    private final QuenchingRecipe recipe;

    public QuenchingEmiRecipe(RecipeHolder<QuenchingRecipe> holder) {
        super(MoltaCategories.QUENCHING, emiId("quenching", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput(), recipe.getInputCount()));
        if (!recipe.getQuenchFluid().isEmpty()) {
            inputs.add(fluid(recipe.getQuenchFluid()));
        }
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput(), recipe.getInputCount()), 12, 17);
        if (!recipe.getQuenchFluid().isEmpty()) {
            tank(widgets, fluid(recipe.getQuenchFluid()), 38, 6, recipe.getQuenchFluid().getAmount());
        }
        slot(widgets, stack(recipe.getResult()), 108, 17);
        arrow(widgets, 69, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 32, true, recipe.getTicks(), true);
    }
}
