package com.kuronami.molta.neoforge.adapter;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/** 26.4 shape: extra menu data is written by the provider itself. */
public final class MoltaMenuOpening {
    private MoltaMenuOpening() {
    }

    public static void openBlockMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(wrap(provider, (menu, buf) -> buf.writeBlockPos(pos)));
    }

    public static void openEntityMenu(ServerPlayer player, MenuProvider provider, int entityId) {
        player.openMenu(wrap(provider, (menu, buf) -> buf.writeInt(entityId)));
    }

    private static MenuProvider wrap(MenuProvider delegate, DataWriter writer) {
        return new MenuProvider() {
            @Override
            public net.minecraft.network.chat.Component getDisplayName() {
                return delegate.getDisplayName();
            }

            @Override
            public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
                return delegate.createMenu(containerId, inventory, player);
            }

            @Override
            public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
                writer.write(menu, buffer);
            }
        };
    }

    private interface DataWriter {
        void write(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer);
    }
}
