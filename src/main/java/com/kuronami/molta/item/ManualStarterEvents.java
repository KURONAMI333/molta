package com.kuronami.molta.item;

import com.kuronami.molta.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ManualStarterEvents {
    private static final String GIVEN_KEY = "molta_manual_given";

    private ManualStarterEvents() {
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIVEN_KEY) || player.getPersistentData().getBoolean(GIVEN_KEY)) {
            return;
        }
        persisted.putBoolean(GIVEN_KEY, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        ItemStack stack = new ItemStack(ModItems.ENGINEERS_MANUAL.get());
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
