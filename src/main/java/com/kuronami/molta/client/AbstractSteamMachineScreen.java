package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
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

    /** JEI/EMI steampunk card atlas; its footer badges (v=72) double as profile icons. */
    protected static final ResourceLocation CARD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/jei_molta.png");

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

    /** Tooltip queued during {@code renderBg}; drawn in the tooltip phase so it stays on top. */
    private Component pendingTooltip;

    protected AbstractSteamMachineScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        pendingTooltip = null;
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (pendingTooltip != null) {
            guiGraphics.renderTooltip(font, pendingTooltip, mouseX, mouseY);
            pendingTooltip = null;
        }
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

    /** Compact 14x14 toggle plate: brass while off, red while on, vent slits only. */
    protected void drawOverdriveToggle(GuiGraphics guiGraphics, int relX, int relY, boolean on) {
        int x = leftPos + relX;
        int y = topPos + relY;
        guiGraphics.fill(x, y, x + 14, y + 14, 0xFF2B2118);
        guiGraphics.fill(x + 1, y + 1, x + 13, y + 13, on ? 0xFFA82018 : 0xFF8A6D22);
        guiGraphics.fill(x + 3, y + 4, x + 11, y + 5, 0xFF17110C);
        guiGraphics.fill(x + 3, y + 6, x + 11, y + 7, 0xFF17110C);
        guiGraphics.fill(x + 3, y + 8, x + 11, y + 9, 0xFF17110C);
        if (on) {
            guiGraphics.fill(x + 5, y + 10, x + 9, y + 11, 0xFFFFD98A);
        }
    }

    /** Draws only the steam bar (processing machines have no water tank). */
    protected void renderSteamBar(GuiGraphics guiGraphics, int mouseX, int mouseY, int steam, int capacity) {
        drawBar(guiGraphics, leftPos + steamBarX(), topPos + steamBarY(), steamBarU(), steam, capacity);
        if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            pendingTooltip = Component.literal(formatAmount(steam, capacity));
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
            pendingTooltip = Component.literal(formatAmount(water, barCapacity(0)));
        } else if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            pendingTooltip = Component.literal(formatAmount(steam, barCapacity(1)));
        }
    }

    /**
     * Live pressure readout at the top-right header (right edge 7px from the
     * GUI edge, y=5, above the upgrade slots): profile icon plus the current
     * pressure in BAR, tinted by band. Hover shows only the band range, or the
     * regulator cap while a regulator feeds this machine.
     */
    protected void renderPressureReadout(GuiGraphics guiGraphics,
            AbstractSteamProcessingBlockEntity machine, int syncedSteamMb, int mouseX, int mouseY) {
        if (machine == null) {
            return;
        }
        boolean superheated = machine.isClientSuperheatedSteam();
        SteamPressureLogic.Profile profile = machine.pressureProfile();
        double bar = machine.estimateClientPressureBar(syncedSteamMb);
        SteamPressureLogic.Band band = SteamPressureLogic.classify(bar, profile, superheated);
        int color = switch (band) {
            case LOW -> 0xFF4A5A6A;
            case OPTIMAL -> 0xFF286E24;
            case HIGH -> 0xFFA65A10;
            case OVERPRESSURE -> 0xFFA82018;
        };
        String text = String.format(Locale.ROOT, "%.1f BAR", bar);
        int iconU = profile == SteamPressureLogic.Profile.PRECISION ? 48 : 36;
        int blockWidth = 10 + 2 + font.width(text);
        int x = leftPos + imageWidth - 7 - blockWidth;
        int y = topPos + 5;
        guiGraphics.blit(CARD_TEXTURE, x, y, iconU, 72, 10, 10, 256, 256);
        guiGraphics.drawString(font, text, x + 12, y + 1, color, false);
        if (mouseX >= x && mouseX < x + blockWidth && mouseY >= y && mouseY < y + 10) {
            double cap = machine.clientRegulatorCapBar();
            String tip;
            if (cap > 0.0) {
                tip = String.format(Locale.ROOT, "CAP %.1f BAR", cap);
            } else {
                tip = SteamPressureLogic.rangeLabel(profile, superheated);
            }
            pendingTooltip = Component.literal(tip);
        }
    }

    protected static String formatAmount(int amount, int capacity) {
        return String.format(Locale.ROOT, "%,d / %,d mB", amount, capacity);
    }
}
