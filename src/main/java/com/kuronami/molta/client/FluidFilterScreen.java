package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.FluidFilterMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class FluidFilterScreen extends AbstractSteamMachineScreen<FluidFilterMenu> {
    private static final ResourceLocation TEXTURE_FILTER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/fluid_filter_gui.png");

    public FluidFilterScreen(FluidFilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE_FILTER;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return 1;
    }
}
