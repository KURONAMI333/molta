package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.MeltingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class MeltingEmiRecipe extends MoltaEmiRecipe {
    private final MeltingRecipe recipe;

    public MeltingEmiRecipe(RecipeHolder<MeltingRecipe> holder) {
        super(MoltaCategories.MELTING, emiId("melting", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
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
        arrow(widgets, 58, 17);
        footer(widgets, 24, false, recipe.getTicks(), true);
    }
}
