package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

public record QuenchingRecipeInput(ItemStack item, FluidStack fluid) implements RecipeInput {
    public QuenchingRecipeInput {
        if (item == null) {
            item = ItemStack.EMPTY;
        }
        if (fluid == null) {
            fluid = FluidStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        if (index != 0) {
            throw new IllegalArgumentException("No item for index " + index);
        }
        return item;
    }

    @Override
    public int size() {
        return 1;
    }
}
