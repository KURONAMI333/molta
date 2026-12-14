package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.OreWasherBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.OreWasherMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class OreWasherScreen extends AbstractSteamMachineScreen<OreWasherMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/ore_washer_gui.png");
    private static final int WATER_BAR_X = 30;
    private static final int WATER_BAR_Y = 17;
    private static final int WATER_U = 188;
    private static final int ARROW_X = 73;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 188;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;

    public OreWasherScreen(OreWasherMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE;
    }

    @Override
    protected int steamBarX() {
        return 14;
    }

    @Override
    protected int steamBarY() {
        return 17;
    }

    @Override
    protected int steamBarU() {
        return 176;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 1 ? OreWasherBlockEntity.WATER_CAPACITY_MB
                : AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0),
                    AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            drawBar(guiGraphics, leftPos + WATER_BAR_X, topPos + WATER_BAR_Y, WATER_U, data.value(1),
                    OreWasherBlockEntity.WATER_CAPACITY_MB);
            if (mouseX >= leftPos + WATER_BAR_X && mouseX < leftPos + WATER_BAR_X + BAR_W
                    && mouseY >= topPos + WATER_BAR_Y && mouseY < topPos + WATER_BAR_Y + BAR_H) {
                guiGraphics.renderTooltip(font, Component.literal(
                        formatAmount(data.value(1), OreWasherBlockEntity.WATER_CAPACITY_MB)), mouseX, mouseY);
            }
            drawArrow(guiGraphics, data.value(2), data.value(3));
        }
        renderPressureReadout(guiGraphics, menu.machine(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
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
