package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.Locale;

/**
 * Base screen for steam machines: 176x166, title and inventory labels only,
 * vertical fluid bars (sprite columns beside the main texture) with a numeric
 * hover tooltip. No explanatory text.
 */
public abstract class AbstractSteamMachineScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_boiler_gui.png");

    protected static final int BAR_W = 10;
    protected static final int BAR_H = 50;
    protected static final int WATER_BAR_X = 16;
    protected static final int WATER_BAR_Y = 18;
    protected static final int WATER_U = 176;
    protected static final int STEAM_BAR_X = 96;
    protected static final int STEAM_BAR_Y = 18;
    protected static final int STEAM_U = 188;
    /** Tick-mark overlay sprite column (10x50 at u=224, v=0), drawn over every bar. */
    protected static final int BAR_OVERLAY_U = 224;

    protected AbstractSteamMachineScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    /** Synced fluid/burn values from the menu data. */
    protected abstract IntSplitContainerData syncedData();

    protected abstract int barCapacity(int barIndex);

    /** GUI texture for this screen. Defaults to the boiler texture. */
    protected ResourceLocation guiTexture() {
        return TEXTURE;
    }

    /** Steam bar position (defaults to the boiler layout). */
    protected int steamBarX() {
        return STEAM_BAR_X;
    }

    protected int steamBarY() {
        return STEAM_BAR_Y;
    }

    protected int steamBarU() {
        return STEAM_U;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(guiTexture(), leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    /** Draws a vertical bar filled from the bottom by {@code amount}/{@code capacity}. */
    protected void drawBar(GuiGraphics guiGraphics, int x, int y, int u, int amount, int capacity) {
        if (capacity > 0 && amount > 0) {
            int fill = Math.max(0, Math.min(BAR_H, Math.round(BAR_H * (amount / (float) capacity))));
            if (fill > 0) {
                // Sprite column is BAR_H tall starting at v=0; take its bottom {@code fill} rows.
                guiGraphics.blit(guiTexture(), x, y + BAR_H - fill, u, BAR_H - fill, BAR_W, fill, 256, 256);
            }
        }
        RenderSystem.enableBlend();
        guiGraphics.blit(guiTexture(), x, y, BAR_OVERLAY_U, 0, BAR_W, BAR_H, 256, 256);
    }

    /** Draws only the steam bar (processing machines have no water tank). */
    protected void renderSteamBar(GuiGraphics guiGraphics, int mouseX, int mouseY, int steam, int capacity) {
        drawBar(guiGraphics, leftPos + steamBarX(), topPos + steamBarY(), steamBarU(), steam, capacity);
        if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            guiGraphics.renderTooltip(font, Component.literal(formatAmount(steam, capacity)),
                    mouseX, mouseY);
        }
    }

    protected void renderFluidBars(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        IntSplitContainerData data = syncedData();
        if (data == null) {
            return;
        }
        int water = data.value(0);
        int steam = data.value(1);
        drawBar(guiGraphics, leftPos + WATER_BAR_X, topPos + WATER_BAR_Y, WATER_U, water,
                barCapacity(0));
        drawBar(guiGraphics, leftPos + steamBarX(), topPos + steamBarY(), steamBarU(), steam,
                barCapacity(1));
        if (mouseX >= leftPos + WATER_BAR_X && mouseX < leftPos + WATER_BAR_X + BAR_W
                && mouseY >= topPos + WATER_BAR_Y && mouseY < topPos + WATER_BAR_Y + BAR_H) {
            guiGraphics.renderTooltip(font, Component.literal(formatAmount(water, barCapacity(0))),
                    mouseX, mouseY);
        } else if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            guiGraphics.renderTooltip(font, Component.literal(formatAmount(steam, barCapacity(1))),
                    mouseX, mouseY);
        }
    }

    protected static String formatAmount(int amount, int capacity) {
        return String.format(Locale.ROOT, "%,d / %,d mB", amount, capacity);
    }
}
