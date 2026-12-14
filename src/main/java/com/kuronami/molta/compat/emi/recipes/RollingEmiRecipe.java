package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.RollingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class RollingEmiRecipe extends MoltaEmiRecipe {
    private final RollingRecipe recipe;

    public RollingEmiRecipe(RecipeHolder<RollingRecipe> holder) {
        super(MoltaCategories.ROLLING, emiId("rolling", holder.id()), 104, 40);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput(), recipe.getInputCount()));
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getInput(), recipe.getInputCount()), 14, 10).recipeContext(this);
        arrow(widgets, 40, 12);
        widgets.addSlot(stack(recipe.getResult()), 68, 10).recipeContext(this);
        if (recipe.getInputCount() > 1) {
            text(widgets, "x" + recipe.getInputCount(), 16, 30);
        }
    }
}
