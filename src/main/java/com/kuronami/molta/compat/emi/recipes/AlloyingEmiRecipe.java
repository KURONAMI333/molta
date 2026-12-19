package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.AlloyingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class AlloyingEmiRecipe extends MoltaEmiRecipe {
    private final AlloyingRecipe recipe;

    public AlloyingEmiRecipe(RecipeHolder<AlloyingRecipe> holder) {
        super(MoltaCategories.ALLOYING, emiId("alloying", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(fluidTag(recipe.getInputA(), recipe.getAmountA()));
        inputs.add(fluidTag(recipe.getInputB(), recipe.getAmountB()));
        outputs.add(fluid(recipe.getOutput()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        tank(widgets, fluidTag(recipe.getInputA(), recipe.getAmountA()), 12, 6, recipe.getAmountA());
        tank(widgets, fluidTag(recipe.getInputB(), recipe.getAmountB()), 36, 6, recipe.getAmountB());
        int amount = recipe.getOutput().getAmount();
        tank(widgets, fluid(recipe.getOutput()), 98, 6, amount);
        text(widgets, String.valueOf(amount), 118, 22);
        arrow(widgets, 63, 17);
        footer(widgets, 16, false, recipe.getTicks(), true);
    }
}
