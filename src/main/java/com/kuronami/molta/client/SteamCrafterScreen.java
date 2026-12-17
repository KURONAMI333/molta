package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class SteamCrafterScreen extends AbstractSteamMachineScreen<SteamCrafterMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_crafter_gui.png");
    private static final int MACHINE_HEIGHT = 105;
    private static final int STEAM_X = 10;
    private static final int STEAM_Y = 18;
    private static final int STEAM_U = 176;
    private static final int ARROW_X = 86;
    private static final int ARROW_Y = 37;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;

    public SteamCrafterScreen(SteamCrafterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageHeight = 196;
        this.inventoryLabelY = 105;
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE;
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
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(guiTexture(), leftPos, topPos, 0, 0, imageWidth, MACHINE_HEIGHT, 256, 256);
        guiGraphics.blit(VANILLA_INVENTORY, leftPos, topPos + MACHINE_HEIGHT, 0, 131,
                imageWidth, imageHeight - MACHINE_HEIGHT, 256, 256);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0),
                    AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.machine(),
                menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }

    private void drawArrow(GuiGraphics guiGraphics, int progress, int effectiveTicks) {
        if (progress <= 0 || effectiveTicks <= 0) {
            return;
        }
        int width = Math.max(0, Math.min(ARROW_W,
                Math.round(ARROW_W * (progress / (float) effectiveTicks))));
        if (width <= 0) {
            return;
        }
        guiGraphics.blit(guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                width, ARROW_H, 256, 256);
    }
}
