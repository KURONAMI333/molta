package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.CastingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Arrays;

public class CastingEmiRecipe extends MoltaEmiRecipe {
    private final CastingRecipe recipe;

    public CastingEmiRecipe(RecipeHolder<CastingRecipe> holder) {
        super(MoltaCategories.CASTING, emiId("casting", holder.id()), 118, 54);
        this.recipe = holder.value();
        inputs.add(fluidTag(recipe.getFluid(), recipe.getAmount()));
        // The cast is reusable: register as catalyst only so EMI recipe tree does not mark it consumed.
        catalysts.add(ing(recipe.getCast()));
        if (recipe.getResultTag().isPresent()) {
            Arrays.stream(Ingredient.of(recipe.getResultTag().get()).getItems())
                    .findFirst()
                    .map(item -> EmiStack.of(item.copy()))
                    .ifPresent(outputs::add);
        } else if (!recipe.getResult().isEmpty()) {
            outputs.add(stack(recipe.getResult()));
        }
    }

    private EmiIngredient castSlot() {
        ItemStack[] items = recipe.getCast().getItems();
        if (items.length == 1) {
            EmiStack cast = EmiStack.of(items[0].copy());
            return cast.setRemainder(EmiStack.of(items[0].copy()));
        }
        return ing(recipe.getCast());
    }

    private EmiIngredient resultSlot() {
        if (recipe.getResultTag().isPresent()) {
            return EmiIngredient.of(Ingredient.of(recipe.getResultTag().get()));
        }
        return stack(recipe.getResult());
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addTank(fluidTag(recipe.getFluid(), recipe.getAmount()), 10, 18, 16, 16,
                capacity(recipe.getAmount())).recipeContext(this);
        widgets.addSlot(castSlot(), 40, 18).catalyst(true).recipeContext(this);
        arrow(widgets, 64, 20);
        widgets.addSlot(resultSlot(), 90, 18).recipeContext(this);
        text(widgets, String.valueOf(recipe.getAmount()), 12, 40);
    }
}
