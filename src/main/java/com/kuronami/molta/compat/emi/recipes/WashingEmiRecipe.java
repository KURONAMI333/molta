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
        super(MoltaCategories.WASHING, emiId("washing", holder.id()), 128, 66);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput()));
        if (recipe.getWaterMb() > 0) {
            inputs.add(EmiStack.of(Fluids.WATER, recipe.getWaterMb()));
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
        widgets.addSlot(ing(recipe.getInput()), 6, 24).recipeContext(this);
        if (recipe.getWaterMb() > 0) {
            widgets.addTank(EmiStack.of(Fluids.WATER, recipe.getWaterMb()), 28, 24, 16, 18,
                    capacity(recipe.getWaterMb())).recipeContext(this);
            text(widgets, String.valueOf(recipe.getWaterMb()), 24, 46);
        }
        arrow(widgets, 50, 25);
        widgets.addSlot(stack(recipe.getPrimaryOutput()), 84, 4).recipeContext(this);
        if (!recipe.getBonusPrimaryNugget().isEmpty()) {
            widgets.addSlot(chanceStack(recipe.getBonusPrimaryNugget(), recipe.getBonusPrimaryChance()), 84, 24)
                    .recipeContext(this);
            if (recipe.getBonusPrimaryChance() > 0.0F) {
                text(widgets, chanceText(recipe.getBonusPrimaryChance()), 84, 44);
            }
        }
        if (!recipe.getBonusByproductNugget().isEmpty()) {
            widgets.addSlot(chanceStack(recipe.getBonusByproductNugget(), recipe.getBonusByproductChance()), 104, 24)
                    .recipeContext(this);
            if (recipe.getBonusByproductChance() > 0.0F) {
                text(widgets, chanceText(recipe.getBonusByproductChance()), 104, 44);
            }
        }
    }
}
