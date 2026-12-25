package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.WashingRecipe;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;

public class WashingEmiRecipe extends MoltaEmiRecipe {
    private final WashingRecipe recipe;

    public WashingEmiRecipe(RecipeHolder<WashingRecipe> holder) {
        super(MoltaCategories.WASHING, emiId("washing", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        if (recipe.getWaterMb() > 0) {
            inputs.add(EmiStack.of(Fluids.WATER, emiAmount(recipe.getWaterMb())));
        }
        outputs.add(stack(recipe.getPrimaryOutput()));
        if (!recipe.getBonusPrimaryNugget().isEmpty()) {
            outputs.add(chanceStack(recipe.getBonusPrimaryNugget(), recipe.getBonusPrimaryChance()));
        }
        if (!recipe.getBonusByproductNugget().isEmpty()) {
            outputs.add(chanceStack(recipe.getBonusByproductNugget(), recipe.getBonusByproductChance()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        if (recipe.getWaterMb() > 0) {
            tank(widgets, EmiStack.of(Fluids.WATER, emiAmount(recipe.getWaterMb())), 8, 6, recipe.getWaterMb());
        }
        slot(widgets, ing(recipe.getInput()), 32, 17);
        slot(widgets, stack(recipe.getPrimaryOutput()), 86, 10);
        if (!recipe.getBonusPrimaryNugget().isEmpty()) {
            slot(widgets, chanceStack(recipe.getBonusPrimaryNugget(), recipe.getBonusPrimaryChance()), 106, 10);
            if (recipe.getBonusPrimaryChance() > 0.0F) {
                text(widgets, chanceText(recipe.getBonusPrimaryChance()), 106, 30);
            }
        }
        if (!recipe.getBonusByproductNugget().isEmpty()) {
            slot(widgets, chanceStack(recipe.getBonusByproductNugget(), recipe.getBonusByproductChance()), 126, 10);
            if (recipe.getBonusByproductChance() > 0.0F) {
                text(widgets, chanceText(recipe.getBonusByproductChance()), 124, 30);
            }
        }
        arrow(widgets, 55, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 20, false, recipe.getTicks(), true);
    }
}
