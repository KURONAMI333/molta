package com.kuronami.molta.recipe;

import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * Input snapshot for {@link DigestingRecipe}: primary item, optional secondary
 * item, and optional fluid tank stack.
 */
public record DigestingRecipeInput(ItemStack primary, ItemStack secondary, MoltaFluidStack fluid)
        implements RecipeInput {
    public DigestingRecipeInput {
        if (primary == null) {
            primary = ItemStack.EMPTY;
        }
        if (secondary == null) {
            secondary = ItemStack.EMPTY;
        }
        if (fluid == null) {
            fluid = MoltaFluidStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> primary;
            case 1 -> secondary;
            default -> throw new IllegalArgumentException("No item for index " + index);
        };
    }

    @Override
    public int size() {
        return 2;
    }
}
