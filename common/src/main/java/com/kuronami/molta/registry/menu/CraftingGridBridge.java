package com.kuronami.molta.registry.menu;

import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * Exposes vanilla {@link CraftingMenu#slotChangedCraftingGrid} so menus that do not directly
 * extend {@link CraftingMenu} still run the standard crafting-result update path.
 */
public final class CraftingGridBridge extends CraftingMenu {
    private CraftingGridBridge() {
        super(0, new Inventory((Player) null));
    }

    public static void updateCraftingResult(
            AbstractContainerMenu menu,
            Level level,
            Player player,
            CraftingContainer craftSlots,
            ResultContainer resultSlots,
            @Nullable RecipeHolder<CraftingRecipe> recipe) {
        slotChangedCraftingGrid(menu, level, player, craftSlots, resultSlots, recipe);
    }
}
