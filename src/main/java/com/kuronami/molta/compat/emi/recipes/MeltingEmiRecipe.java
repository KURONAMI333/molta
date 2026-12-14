package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.MeltingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class MeltingEmiRecipe extends MoltaEmiRecipe {
    private final MeltingRecipe recipe;

    public MeltingEmiRecipe(RecipeHolder<MeltingRecipe> holder) {
        super(MoltaCategories.MELTING, emiId("melting", holder.id()), 118, 56);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        outputs.add(fluid(recipe.getOutput()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getInput()), 16, 18).recipeContext(this);
        arrow(widgets, 42, 20);
        int amount = recipe.getOutput().getAmount();
        widgets.addTank(fluid(recipe.getOutput()), 82, 8, 16, 18, capacity(amount)).recipeContext(this);
        text(widgets, String.valueOf(amount), 84, 46);
    }
}
