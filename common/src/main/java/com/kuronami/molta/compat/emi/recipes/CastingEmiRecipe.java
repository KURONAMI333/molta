package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.compat.emi.MoltaCategories;
import com.kuronami.molta.recipe.CastingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Arrays;

public class CastingEmiRecipe extends MoltaEmiRecipe {
    private final CastingRecipe recipe;

    public CastingEmiRecipe(RecipeHolder<CastingRecipe> holder) {
        super(MoltaCategories.CASTING, emiId("casting", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(fluidTag(recipe.getFluid(), recipe.getAmount()));
        if (recipe.isConsumeCast()) {
            // Molten coating consumes the base item, so it is a real input.
            inputs.add(ing(recipe.getCast()));
        } else {
            // The cast is reusable: register as catalyst only so EMI recipe tree does not mark it consumed.
            catalysts.add(ing(recipe.getCast()));
        }
        var level = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        var resolved = recipe.resolveResult(level);
        if (!resolved.isEmpty()) {
            outputs.add(stack(resolved));
        } else if (recipe.getResultTag().isPresent()) {
            Arrays.stream(Ingredient.of(recipe.getResultTag().get()).getItems())
                    .findFirst()
                    .map(item -> EmiStack.of(item.copy()))
                    .ifPresent(outputs::add);
        }
    }

    private EmiIngredient castSlot() {
        ItemStack[] items = recipe.getCast().getItems();
        if (items.length == 1) {
            EmiStack cast = EmiStack.of(items[0].copy());
            if (recipe.isConsumeCast()) {
                return cast;
            }
            return cast.setRemainder(EmiStack.of(items[0].copy()));
        }
        return ing(recipe.getCast());
    }

    private EmiIngredient resultSlot() {
        var level = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        var resolved = recipe.resolveResult(level);
        if (!resolved.isEmpty()) {
            return stack(resolved);
        }
        if (recipe.getResultTag().isPresent()) {
            return EmiIngredient.of(Ingredient.of(recipe.getResultTag().get()));
        }
        return stack(recipe.getResult());
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        tank(widgets, fluidTag(recipe.getFluid(), recipe.getAmount()), 14, 6, recipe.getAmount());
        slot(widgets, castSlot(), 44, 17).catalyst(!recipe.isConsumeCast());
        slot(widgets, resultSlot(), 112, 17);
        arrow(widgets, 74, 17);
        footer(widgets, 16, false, recipe.getTicks(), true);
    }
}
