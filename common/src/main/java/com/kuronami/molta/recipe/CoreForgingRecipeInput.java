package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** Three forge slots of the Magma Core, order-independent. */
public record CoreForgingRecipeInput(ItemStack slot0, ItemStack slot1, ItemStack slot2)
        implements RecipeInput {
    public CoreForgingRecipeInput {
        slot0 = slot0 == null ? ItemStack.EMPTY : slot0;
        slot1 = slot1 == null ? ItemStack.EMPTY : slot1;
        slot2 = slot2 == null ? ItemStack.EMPTY : slot2;
    }

    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> slot0;
            case 1 -> slot1;
            case 2 -> slot2;
            default -> throw new IllegalArgumentException("No item for index " + index);
        };
    }

    @Override
    public int size() {
        return 3;
    }
}
