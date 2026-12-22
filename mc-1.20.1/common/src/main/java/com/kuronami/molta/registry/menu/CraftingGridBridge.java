package com.kuronami.molta.registry.menu;

import com.mojang.datafixers.util.Pair;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Exposes vanilla crafting-grid result updating so menus that do not directly
 * extend {@link CraftingMenu} still run the standard crafting-result update path,
 * optionally preferring a previously chosen recipe id.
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
            @Nullable ResourceLocation preferredRecipeId) {
        if (level.isClientSide) {
            return;
        }
        ServerPlayer serverPlayer = (ServerPlayer) player;
        ItemStack result = ItemStack.EMPTY;
        Optional<Pair<ResourceLocation, CraftingRecipe>> optional = level.getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, craftSlots, level, preferredRecipeId);
        if (optional.isPresent()) {
            CraftingRecipe craftingRecipe = optional.get().getSecond();
            if (resultSlots.setRecipeUsed(level, serverPlayer, craftingRecipe)) {
                ItemStack assembled = craftingRecipe.assemble(craftSlots, level.registryAccess());
                if (assembled.isItemEnabled(level.enabledFeatures())) {
                    result = assembled;
                }
            }
        }
        resultSlots.setItem(0, result);
        menu.setRemoteSlot(0, result);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                menu.containerId, menu.incrementStateId(), 0, result));
    }
}
