package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import com.kuronami.molta.transfer.MoltaFluidStack;

public record QuenchingRecipeInput(ItemStack item, MoltaFluidStack fluid) implements RecipeInput {
    public QuenchingRecipeInput {
        if (item == null) {
            item = ItemStack.EMPTY;
        }
        if (fluid == null) {
            fluid = MoltaFluidStack.EMPTY;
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
