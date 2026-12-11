package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

public record AlloyingRecipeInput(FluidStack fluidA, FluidStack fluidB) implements RecipeInput {
    public AlloyingRecipeInput {
        if (fluidA == null) {
            fluidA = FluidStack.EMPTY;
        }
        if (fluidB == null) {
            fluidB = FluidStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 2;
    }
}
