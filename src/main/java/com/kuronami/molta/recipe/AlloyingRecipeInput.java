package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import com.kuronami.molta.transfer.MoltaFluidStack;

public record AlloyingRecipeInput(MoltaFluidStack fluidA, MoltaFluidStack fluidB) implements RecipeInput {
    public AlloyingRecipeInput {
        if (fluidA == null) {
            fluidA = MoltaFluidStack.EMPTY;
        }
        if (fluidB == null) {
            fluidB = MoltaFluidStack.EMPTY;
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
