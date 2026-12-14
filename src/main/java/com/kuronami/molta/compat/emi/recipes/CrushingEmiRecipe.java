package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.CrushingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class CrushingEmiRecipe extends MoltaEmiRecipe {
    private final CrushingRecipe recipe;

    public CrushingEmiRecipe(RecipeHolder<CrushingRecipe> holder) {
        super(MoltaCategories.CRUSHING, emiId("crushing", holder.id()), 118, 56);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        outputs.add(stack(recipe.getPrimaryOutput()));
        if (!recipe.getSecondaryOutput().isEmpty()) {
            outputs.add(chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getInput()), 16, 18).recipeContext(this);
        arrow(widgets, 42, 20);
        widgets.addSlot(stack(recipe.getPrimaryOutput()), 82, 8).recipeContext(this);
        if (!recipe.getSecondaryOutput().isEmpty()) {
            widgets.addSlot(chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()), 82, 28)
                    .recipeContext(this);
            if (recipe.getSecondaryChance() > 0.0F) {
                text(widgets, chanceText(recipe.getSecondaryChance()), 84, 46);
            }
        }
    }
}
