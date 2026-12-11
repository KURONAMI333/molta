package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

public record CastingRecipeInput(FluidStack fluid, ItemStack cast) implements RecipeInput {
    public CastingRecipeInput {
        if (fluid == null) {
            fluid = FluidStack.EMPTY;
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
