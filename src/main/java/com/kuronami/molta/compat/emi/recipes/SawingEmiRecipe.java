package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.SawingRecipe;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class SawingEmiRecipe extends MoltaEmiRecipe {
    private final SawingRecipe recipe;

    public SawingEmiRecipe(RecipeHolder<SawingRecipe> holder) {
        super(MoltaCategories.SAWING, emiId("sawing", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        outputs.add(stack(recipe.getOutput()));
        if (!recipe.getSecondaryOutput().isEmpty()) {
            outputs.add(chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput()), 22, 17);
        slot(widgets, stack(recipe.getOutput()), 96, 7);
        if (!recipe.getSecondaryOutput().isEmpty()) {
            slot(widgets, chanceStack(recipe.getSecondaryOutput(), recipe.getSecondaryChance()), 96, 28);
            if (recipe.getSecondaryChance() > 0.0F) {
                text(widgets, chanceText(recipe.getSecondaryChance()), 118, 32);
            }
        }
        arrow(widgets, 56, 17);
        footer(widgets, 12, false, recipe.getTicks(), false);
    }
}
