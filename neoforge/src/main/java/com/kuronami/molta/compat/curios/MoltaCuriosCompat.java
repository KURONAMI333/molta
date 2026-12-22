package com.kuronami.molta.compat.curios;

import com.kuronami.molta.item.SteamBacktankItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import javax.annotation.Nullable;

/**
 * Curios lookup for a backtank worn in a Curios slot.
 * Referenced only while the {@code curios} mod is loaded; must never be
 * touched from code paths that run without Curios installed.
 */
public final class MoltaCuriosCompat {
    private MoltaCuriosCompat() {
    }

    /** First worn backtank among the player's Curios slots, or {@code null}. */
    @Nullable
    public static ItemStack findBacktank(Player player) {
        if (player == null) {
            return null;
        }
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inventory -> inventory.findFirstCurio(
                        stack -> stack.getItem() instanceof SteamBacktankItem))
                .map(result -> result.stack())
                .orElse(null);
    }
}
