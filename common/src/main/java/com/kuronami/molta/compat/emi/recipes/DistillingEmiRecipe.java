package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.DistillingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class DistillingEmiRecipe extends MoltaEmiRecipe {
    private final DistillingRecipe recipe;

    public DistillingEmiRecipe(RecipeHolder<DistillingRecipe> holder) {
        super(MoltaCategories.DISTILLING, emiId("distilling", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInputA(), recipe.getInputACount()));
        if (recipe.getInputBCount() > 0) {
            inputs.add(ing(recipe.getInputB(), recipe.getInputBCount()));
        }
        if (!recipe.getInputFluid().isEmpty()) {
            inputs.add(fluid(recipe.getInputFluid()));
        }
        if (!recipe.getOutputFluid().isEmpty()) {
            outputs.add(fluid(recipe.getOutputFluid()));
        }
        if (!recipe.getResult().isEmpty()) {
            outputs.add(stack(recipe.getResult()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInputA(), recipe.getInputACount()), 8, 7);
        if (recipe.getInputBCount() > 0) {
            slot(widgets, ing(recipe.getInputB(), recipe.getInputBCount()), 8, 28);
        }
        if (!recipe.getInputFluid().isEmpty()) {
            tank(widgets, fluid(recipe.getInputFluid()), 34, 6, recipe.getInputFluid().getAmount());
        }
        if (!recipe.getOutputFluid().isEmpty()) {
            int outAmount = recipe.getOutputFluid().getAmount();
            tank(widgets, fluid(recipe.getOutputFluid()), 98, 6, outAmount);
            text(widgets, String.valueOf(outAmount), 118, 22);
        }
        if (!recipe.getResult().isEmpty()) {
            slot(widgets, stack(recipe.getResult()), 98, 28);
        }
        arrow(widgets, 62, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 48, true, recipe.getTicks(), true);
    }
}
