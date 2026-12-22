package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

public record SteamSmeltingRecipeInput(ItemStack primary, ItemStack secondary) implements RecipeInput {
    public SteamSmeltingRecipeInput {
        if (primary == null) {
            primary = ItemStack.EMPTY;
        }
        if (secondary == null) {
            secondary = ItemStack.EMPTY;
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> primary;
            case 1 -> secondary;
            default -> throw new IllegalArgumentException("No item for index " + index);
        };
    }

    @Override
    public int size() {
        return 2;
    }
}
