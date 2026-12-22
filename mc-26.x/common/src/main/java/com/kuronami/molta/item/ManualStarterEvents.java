package com.kuronami.molta.item;

import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class ManualStarterEvents {
    private static final String GIVEN_KEY = "molta_manual_given";

    private ManualStarterEvents() {
    }

    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (MoltaPlatform.get().hasPersistentFlag(player, GIVEN_KEY)) {
            return;
        }
        MoltaPlatform.get().setPersistentFlag(player, GIVEN_KEY);
        ItemStack stack = new ItemStack(ModItems.ENGINEERS_MANUAL.get());
        if (!player.getInventory().add(stack)) {
            com.kuronami.molta.compat.MoltaCompat.dropItem(player, stack);
        }
    }
}
