package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamHarvesterDockMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Steam harvester dock screen: steam bar (12,18), 5x3 harvest buffer
 * (34,18)-(122,70) and the work arrow while the bot is harvesting. Labels
 * only, no explanatory text.
 */
public class SteamHarvesterDockScreen extends AbstractSteamMachineScreen<SteamHarvesterDockMenu> {
    private static final ResourceLocation TEXTURE_DOCK =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_dock_gui.png");
    private static final int STEAM_X = 12;
    private static final int STEAM_Y = 18;
    private static final int BAR_U = 176;
    private static final int ARROW_X = 134;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;

    public SteamHarvesterDockScreen(SteamHarvesterDockMenu menu, Inventory playerInventory,
            Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE_DOCK;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return SteamHarvesterDockBlockEntity.CAPACITY_MB;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        int steam = data.value(0);
        boolean active = data.value(1) != 0;
        drawBar(guiGraphics, leftPos + STEAM_X, topPos + STEAM_Y, BAR_U, steam, barCapacity(0));
        if (mouseX >= leftPos + STEAM_X && mouseX < leftPos + STEAM_X + BAR_W
                && mouseY >= topPos + STEAM_Y && mouseY < topPos + STEAM_Y + BAR_H) {
            queueTooltip(fluidTooltip(null, "steam", steam, barCapacity(0)));
        }
        if (active) {
            guiGraphics.blit(guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                    ARROW_W, ARROW_H, 256, 256);
        }
    }
}
