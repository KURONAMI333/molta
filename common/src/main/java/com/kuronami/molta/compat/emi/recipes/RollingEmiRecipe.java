package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.RollingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class RollingEmiRecipe extends MoltaEmiRecipe {
    private final RollingRecipe recipe;

    public RollingEmiRecipe(RecipeHolder<RollingRecipe> holder) {
        super(MoltaCategories.ROLLING, emiId("rolling", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput(), recipe.getInputCount()));
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput(), recipe.getInputCount()), 26, 17);
        slot(widgets, stack(recipe.getResult()), 102, 17);
        arrow(widgets, 60, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 8, false, recipe.getTicks(), false);
    }
}
