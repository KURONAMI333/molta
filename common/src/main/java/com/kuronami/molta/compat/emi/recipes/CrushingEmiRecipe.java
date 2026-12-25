package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.CrushingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class CrushingEmiRecipe extends MoltaEmiRecipe {
    private final CrushingRecipe recipe;

    public CrushingEmiRecipe(RecipeHolder<CrushingRecipe> holder) {
        super(MoltaCategories.CRUSHING, emiId("crushing", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        outputs.add(stack(recipe.getPrimaryOutput()));
        if (!recipe.getSecondaryOutput().isEmpty()) {
            outputs.add(chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput()), 22, 17);
        slot(widgets, stack(recipe.getPrimaryOutput()), 96, 7);
        if (!recipe.getSecondaryOutput().isEmpty()) {
            slot(widgets, chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()), 96, 28);
            if (recipe.getSecondaryChance() > 0.0F) {
                text(widgets, chanceText(recipe.getSecondaryChance()), 118, 32);
            }
        }
        arrow(widgets, 55, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 16, false, recipe.getTicks(), false);
    }
}
