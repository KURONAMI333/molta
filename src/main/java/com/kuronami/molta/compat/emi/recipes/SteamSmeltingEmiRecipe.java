package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.crafting.RecipeHolder;

public class SteamSmeltingEmiRecipe extends MoltaEmiRecipe {
    private final SteamSmeltingRecipe recipe;

    public SteamSmeltingEmiRecipe(RecipeHolder<SteamSmeltingRecipe> holder) {
        super(MoltaCategories.STEAM_SMELTING, emiId("steam_smelting", holder.id()), 150, 44);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getPrimaryIngredient(), recipe.getPrimaryCount()));
        if (recipe.getSecondaryCount() > 0) {
            inputs.add(ing(recipe.getSecondaryIngredient(), recipe.getSecondaryCount()));
        }
        outputs.add(stack(recipe.getResult()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(ing(recipe.getPrimaryIngredient(), recipe.getPrimaryCount()), 6, 12).recipeContext(this);
        if (recipe.getSecondaryCount() > 0) {
            widgets.addTexture(EmiTexture.PLUS, 30, 16);
            widgets.addSlot(ing(recipe.getSecondaryIngredient(), recipe.getSecondaryCount()), 48, 12)
                    .recipeContext(this);
        }
        arrow(widgets, 82, 14);
        widgets.addSlot(stack(recipe.getResult()), 116, 12).recipeContext(this);
        if (recipe.getPrimaryCount() > 1) {
            text(widgets, "x" + recipe.getPrimaryCount(), 8, 32);
        }
        if (recipe.getSecondaryCount() > 1) {
            text(widgets, "x" + recipe.getSecondaryCount(), 50, 32);
        }
    }
}
