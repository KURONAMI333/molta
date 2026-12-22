package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import com.kuronami.molta.transfer.MoltaFluidStack;

public record DistillingRecipeInput(ItemStack itemA, ItemStack itemB, MoltaFluidStack fluid) implements RecipeInput {
    public DistillingRecipeInput {
        if (itemA == null) {
            itemA = ItemStack.EMPTY;
        }
        if (itemB == null) {
            itemB = ItemStack.EMPTY;
        }
        if (fluid == null) {
            fluid = MoltaFluidStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> itemA;
            case 1 -> itemB;
            default -> throw new IllegalArgumentException("No item for index " + index);
        };
    }

    @Override
    public int size() {
        return 2;
    }
}
