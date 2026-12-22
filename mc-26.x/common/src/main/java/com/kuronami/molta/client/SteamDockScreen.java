package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamDockMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Steam scavenger dock screen: steam bar at (12,18) over the 176x166 dock
 * plate and vanilla player inventory. Title and inventory labels only.
 */
public class SteamDockScreen extends AbstractSteamMachineScreen<SteamDockMenu> {
    private static final Identifier TEXTURE_DOCK =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_dock_gui.png");
    private static final int STEAM_X = 12;
    private static final int STEAM_Y = 18;
    private static final int STEAM_U = 176;

    public SteamDockScreen(SteamDockMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_DOCK;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return SteamScavengerDockBlockEntity.CAPACITY_MB;
    }

    @Override
    protected int steamBarX() {
        return STEAM_X;
    }

    @Override
    protected int steamBarY() {
        return STEAM_Y;
    }

    @Override
    protected int steamBarU() {
        return STEAM_U;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        int steam = data != null ? data.value(0) : 0;
        renderSteamBar(guiGraphics, mouseX, mouseY, steam, SteamScavengerDockBlockEntity.CAPACITY_MB);
    }
}
