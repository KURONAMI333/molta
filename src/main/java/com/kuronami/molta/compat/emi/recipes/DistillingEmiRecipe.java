package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.DistillingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class DistillingEmiRecipe extends MoltaEmiRecipe {
    private final DistillingRecipe recipe;

    public DistillingEmiRecipe(RecipeHolder<DistillingRecipe> holder) {
        super(MoltaCategories.DISTILLING, emiId("distilling", holder.id()), 130, 54);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInputA(), recipe.getInputACount()));
        if (recipe.getInputBCount() > 0) {
            inputs.add(ing(recipe.getInputB(), recipe.getInputBCount()));
        }
        if (!recipe.getInputFluid().isEmpty()) {
            inputs.add(fluid(recipe.getInputFluid()));
        }
        outputs.add(fluid(recipe.getOutputFluid()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getInputA(), recipe.getInputACount()), 4, 8).recipeContext(this);
        if (recipe.getInputBCount() > 0) {
            widgets.addSlot(ing(recipe.getInputB(), recipe.getInputBCount()), 4, 30).recipeContext(this);
        }
        if (!recipe.getInputFluid().isEmpty()) {
            int amount = recipe.getInputFluid().getAmount();
            widgets.addTank(fluid(recipe.getInputFluid()), 28, 18, 16, 16, capacity(amount)).recipeContext(this);
            text(widgets, String.valueOf(amount), 50, 22);
        }
        arrow(widgets, 60, 20);
        int outAmount = recipe.getOutputFluid().getAmount();
        widgets.addTank(fluid(recipe.getOutputFluid()), 96, 18, 16, 16, capacity(outAmount)).recipeContext(this);
        text(widgets, String.valueOf(recipe.getInputACount()), 24, 12);
        if (recipe.getInputBCount() > 0) {
            text(widgets, String.valueOf(recipe.getInputBCount()), 24, 34);
        }
        text(widgets, String.valueOf(outAmount), 98, 40);
    }
}
