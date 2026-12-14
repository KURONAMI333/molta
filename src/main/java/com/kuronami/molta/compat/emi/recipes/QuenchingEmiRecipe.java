package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.QuenchingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class QuenchingEmiRecipe extends MoltaEmiRecipe {
    private final QuenchingRecipe recipe;

    public QuenchingEmiRecipe(RecipeHolder<QuenchingRecipe> holder) {
        super(MoltaCategories.QUENCHING, emiId("quenching", holder.id()), 118, 54);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput(), recipe.getInputCount()));
        if (!recipe.getQuenchFluid().isEmpty()) {
            inputs.add(fluid(recipe.getQuenchFluid()));
        }
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getInput(), recipe.getInputCount()), 10, 18).recipeContext(this);
        if (!recipe.getQuenchFluid().isEmpty()) {
            int amount = recipe.getQuenchFluid().getAmount();
            widgets.addTank(fluid(recipe.getQuenchFluid()), 34, 18, 16, 16, capacity(amount)).recipeContext(this);
            text(widgets, String.valueOf(amount), 36, 40);
        }
        arrow(widgets, 56, 20);
        widgets.addSlot(stack(recipe.getResult()), 82, 18).recipeContext(this);
    }
}
