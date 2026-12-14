package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.emi.EmiFluidTagResolver;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared helpers for Molta's EMI recipes. Layouts mirror the JEI categories.
 * This whole package is EMI-only and must stay unreferenced from common code.
 */
public abstract class MoltaEmiRecipe extends BasicEmiRecipe {
    protected MoltaEmiRecipe(EmiRecipeCategory category, ResourceLocation id, int width, int height) {
        super(category, id, width, height);
    }

    protected static ResourceLocation emiId(String categoryPath, ResourceLocation recipeId) {
        return ResourceLocation.fromNamespaceAndPath(
                Molta.MODID, categoryPath + "/" + recipeId.getNamespace() + "/" + recipeId.getPath());
    }

    protected static EmiIngredient ing(Ingredient ingredient) {
        return EmiIngredient.of(ingredient);
    }

    protected static EmiIngredient ing(Ingredient ingredient, long count) {
        return EmiIngredient.of(ingredient, count);
    }

    protected static EmiStack stack(ItemStack itemStack) {
        return EmiStack.of(itemStack.copy());
    }

    protected static EmiStack chanceStack(ItemStack itemStack, float chance) {
        EmiStack stack = EmiStack.of(itemStack.copy());
        return chance > 0.0F ? stack.setChance(chance) : stack;
    }

    protected static EmiStack fluid(FluidStack fluidStack) {
        return EmiStack.of(fluidStack.getFluid(), fluidStack.getAmount());
    }

    /** Fluid tag input resolved to concrete fluids (one per fluid type). */
    protected static EmiIngredient fluidTag(TagKey<Fluid> tag, long amount) {
        List<Fluid> fluids = EmiFluidTagResolver.resolve(tag);
        if (fluids.isEmpty()) {
            return EmiIngredient.of(tag, amount);
        }
        List<EmiIngredient> stacks = new ArrayList<>(fluids.size());
        for (Fluid fluid : fluids) {
            stacks.add(EmiStack.of(fluid, amount));
        }
        return stacks.size() == 1 ? stacks.get(0) : EmiIngredient.of(stacks, amount);
    }

    protected static void arrow(WidgetHolder widgets, int x, int y) {
        widgets.addTexture(EmiTexture.EMPTY_ARROW, x, y);
    }

    protected static void text(WidgetHolder widgets, String value, int x, int y) {
        widgets.addText(Component.literal(value), x, y, 0xFF404040, false);
    }

    protected static String chanceText(float chance) {
        return Math.round(chance * 100.0F) + "%";
    }

    protected static int capacity(int amount) {
        return Math.max(1, amount);
    }
}
