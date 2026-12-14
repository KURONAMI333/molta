package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.AlloyingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class AlloyingEmiRecipe extends MoltaEmiRecipe {
    private final AlloyingRecipe recipe;

    public AlloyingEmiRecipe(RecipeHolder<AlloyingRecipe> holder) {
        super(MoltaCategories.ALLOYING, emiId("alloying", holder.id()), 118, 54);
        this.recipe = holder.value();
        inputs.add(fluidTag(recipe.getInputA(), recipe.getAmountA()));
        inputs.add(fluidTag(recipe.getInputB(), recipe.getAmountB()));
        outputs.add(fluid(recipe.getOutput()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addTank(fluidTag(recipe.getInputA(), recipe.getAmountA()), 10, 8, 16, 16,
                capacity(recipe.getAmountA())).recipeContext(this);
        widgets.addTank(fluidTag(recipe.getInputB(), recipe.getAmountB()), 10, 30, 16, 16,
                capacity(recipe.getAmountB())).recipeContext(this);
        arrow(widgets, 42, 20);
        int amount = recipe.getOutput().getAmount();
        widgets.addTank(fluid(recipe.getOutput()), 82, 18, 16, 16, capacity(amount)).recipeContext(this);
        text(widgets, String.valueOf(recipe.getAmountA()), 32, 22);
        text(widgets, String.valueOf(recipe.getAmountB()), 32, 44);
        text(widgets, String.valueOf(amount), 84, 40);
    }
}
