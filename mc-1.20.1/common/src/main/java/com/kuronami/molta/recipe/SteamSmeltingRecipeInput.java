package com.kuronami.molta.recipe;

import net.minecraft.world.item.ItemStack;

public record SteamSmeltingRecipeInput(ItemStack primary, ItemStack secondary) implements MoltaRecipeContainer {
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
