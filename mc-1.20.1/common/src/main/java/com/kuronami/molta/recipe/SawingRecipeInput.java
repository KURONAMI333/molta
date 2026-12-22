package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;

public record SawingRecipeInput(ItemStack item) implements MoltaRecipeContainer {
    public SawingRecipeInput {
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
