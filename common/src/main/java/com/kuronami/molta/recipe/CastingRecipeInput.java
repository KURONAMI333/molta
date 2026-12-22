package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import com.kuronami.molta.transfer.MoltaFluidStack;

public record CastingRecipeInput(MoltaFluidStack fluid, ItemStack cast) implements RecipeInput {
    public CastingRecipeInput {
        if (fluid == null) {
            fluid = MoltaFluidStack.EMPTY;
        }
        if (cast == null) {
            cast = ItemStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return index == 0 ? cast : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 2;
    }
}
