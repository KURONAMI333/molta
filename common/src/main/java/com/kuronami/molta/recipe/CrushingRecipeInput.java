package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

public record CrushingRecipeInput(ItemStack item) implements RecipeInput {
    public CrushingRecipeInput {
        if (item == null) {
            item = ItemStack.EMPTY;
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
