package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class SteamSmeltingEmiRecipe extends MoltaEmiRecipe {
    private final SteamSmeltingRecipe recipe;

    public SteamSmeltingEmiRecipe(RecipeHolder<SteamSmeltingRecipe> holder) {
        super(MoltaCategories.STEAM_SMELTING, emiId("steam_smelting", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getPrimaryIngredient(), recipe.getPrimaryCount()));
        if (recipe.getSecondaryCount() > 0) {
            inputs.add(ing(recipe.getSecondaryIngredient(), recipe.getSecondaryCount()));
        }
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getPrimaryIngredient(), recipe.getPrimaryCount()), 12, 17);
        if (recipe.getSecondaryCount() > 0) {
            widgets.addTexture(EmiTexture.PLUS, 32, 19);
            slot(widgets, ing(recipe.getSecondaryIngredient(), recipe.getSecondaryCount()), 50, 17);
        }
        slot(widgets, stack(recipe.getResult()), 116, 17);
        arrow(widgets, 79, 17);
        pressureRequirement(widgets, recipe.minBar(), recipe.maxBar());
        footer(widgets, 12, false, recipe.getTicks(), false);
    }
}
