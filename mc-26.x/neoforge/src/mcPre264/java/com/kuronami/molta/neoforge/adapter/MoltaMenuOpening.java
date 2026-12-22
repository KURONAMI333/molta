package com.kuronami.molta.neoforge.adapter;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;

/** 26.3 shape: NeoForge extends openMenu with an extra-data writer. */
public final class MoltaMenuOpening {
    private MoltaMenuOpening() {
    }

    public static void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeBlockPos(pos));
    }

    public static void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId) {
        player.openMenu(provider, (RegistryFriendlyByteBuf buf) -> buf.writeInt(entityId));
    }
}
