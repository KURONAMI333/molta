package com.kuronami.molta.recipe;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Minimal {@link Container} adapter for Molta's recipe inputs on 1.20.1, where
 * recipes are matched directly against a {@code Container} subtype instead of
 * a dedicated recipe-input interface. Concrete inputs override only the
 * accessors meaningful to their machine.
 */
public interface MoltaRecipeContainer extends Container {

    @Override
    default int getContainerSize() {
        return 0;
    }

    default int size() {
        return getContainerSize();
    }

    @Override
    default boolean isEmpty() {
        return true;
    }

    @Override
    default ItemStack getItem(int index) {
        return ItemStack.EMPTY;
    }

    @Override
    default ItemStack removeItem(int index, int count) {
        return ItemStack.EMPTY;
    }

    @Override
    default ItemStack removeItemNoUpdate(int index) {
        return ItemStack.EMPTY;
    }

    @Override
    default void setItem(int index, ItemStack stack) {
    }

    @Override
    default void setChanged() {
    }

    @Override
    default boolean stillValid(Player player) {
        return true;
    }

    @Override
    default void clearContent() {
    }
}
