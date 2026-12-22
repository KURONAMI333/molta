package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamAutomatonMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Steam automaton screen: steam bar (10,18), live 3D automaton preview
 * (26,17,46x54) with a thin health gauge under it, and the behaviour mode
 * button (82,59,62x16) in the upper centre. Labels only, no explanatory text.
 */
public class SteamAutomatonScreen extends AbstractSteamMachineScreen<SteamAutomatonMenu> {
    private static final Identifier TEXTURE_AUTOMATON =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_automaton_gui.png");
    private static final int MACHINE_HEIGHT = 124;
    private static final int STEAM_X = 10;
    private static final int STEAM_Y = 18;
    private static final int STEAM_U = 176;
    private static final int PREVIEW_X = 26;
    private static final int PREVIEW_Y = 17;
    private static final int PREVIEW_W = 46;
    private static final int PREVIEW_H = 54;
    private static final int PREVIEW_SCALE = 30;
    private static final int HEALTH_X = PREVIEW_X;
    private static final int HEALTH_Y = PREVIEW_Y + PREVIEW_H + 1;
    private static final int HEALTH_W = PREVIEW_W;
    private static final int HEALTH_H = 3;
    private static final int BUTTON_X = 82;
    private static final int BUTTON_Y = 59;
    private static final int BUTTON_W = 62;
    private static final int BUTTON_H = 16;
    private static final String[] MODE_KEYS = {"follow", "guard", "wait"};

    public SteamAutomatonScreen(SteamAutomatonMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 215);
        this.inventoryLabelY = 124;
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_AUTOMATON;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        IntSplitContainerData data = menu.data();
        return data == null ? SteamAutomatonEntity.STEAM_CAPACITY_MB : Math.max(1, data.value(1));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        extractScreenBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos, topPos, 0, 0, imageWidth, MACHINE_HEIGHT, 256, 256);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), VANILLA_INVENTORY, leftPos, topPos + MACHINE_HEIGHT, 0, 131,
                imageWidth, imageHeight - MACHINE_HEIGHT, 256, 256);

        IntSplitContainerData data = menu.data();
        int steam = data == null ? 0 : data.value(0);
        int maxSteam = barCapacity(0);
        drawBar(guiGraphics, leftPos + STEAM_X, topPos + STEAM_Y, STEAM_U, steam, maxSteam);
        if (mouseX >= leftPos + STEAM_X && mouseX < leftPos + STEAM_X + BAR_W
                && mouseY >= topPos + STEAM_Y && mouseY < topPos + STEAM_Y + BAR_H) {
            queueTooltip(fluidTooltip(null, "steam", steam, maxSteam));
        }

        SteamAutomatonEntity automaton = menu.automaton();
        if (automaton != null) {
            MoltaGui.extractEntityInInventoryFollowsMouse(guiGraphics,
                    leftPos + PREVIEW_X, topPos + PREVIEW_Y,
                    leftPos + PREVIEW_X + PREVIEW_W, topPos + PREVIEW_Y + PREVIEW_H,
                    PREVIEW_SCALE, 0.0625F, mouseX, mouseY, automaton);
        }

        drawHealthGauge(guiGraphics, data);
        drawModeButton(guiGraphics, mouseX, mouseY, modeOrdinal(data));
    }

    private void drawHealthGauge(GuiGraphicsExtractor guiGraphics, IntSplitContainerData data) {
        int health = data == null ? 0 : data.value(2);
        int maxHealth = data == null ? 0 : data.value(3);
        if (maxHealth <= 0) {
            return;
        }
        int x = leftPos + HEALTH_X;
        int y = topPos + HEALTH_Y;
        guiGraphics.fill(x, y, x + HEALTH_W, y + HEALTH_H, 0xFF1A1512);
        int width = Math.max(0, Math.min(HEALTH_W,
                Math.round(HEALTH_W * (health / (float) maxHealth))));
        if (width > 0) {
            guiGraphics.fill(x, y, x + width, y + HEALTH_H, 0xFFD0342C);
        }
    }

    private void drawModeButton(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int modeOrdinal) {
        int x = leftPos + BUTTON_X;
        int y = topPos + BUTTON_Y;
        boolean hovered = mouseX >= x && mouseX < x + BUTTON_W && mouseY >= y && mouseY < y + BUTTON_H;
        guiGraphics.fill(x, y, x + BUTTON_W, y + BUTTON_H, 0xFF2B2118);
        guiGraphics.fill(x + 1, y + 1, x + BUTTON_W - 1, y + BUTTON_H - 1,
                hovered ? 0xFFE8B54A : 0xFFB8843C);
        guiGraphics.fill(x + 2, y + 2, x + BUTTON_W - 2, y + BUTTON_H - 2, 0xFF1B1610);
        Component label = Component.translatable("gui.molta.automaton_mode." + modeKey(modeOrdinal));
        guiGraphics.centeredText(font, label, x + BUTTON_W / 2, y + 4, 0xFFE8DFC8);
    }

    private int modeOrdinal(IntSplitContainerData data) {
        int ordinal = data == null ? 0 : data.value(4);
        return ordinal >= 0 && ordinal < MODE_KEYS.length ? ordinal : 0;
    }

    private String modeKey(int ordinal) {
        return MODE_KEYS[ordinal >= 0 && ordinal < MODE_KEYS.length ? ordinal : 0];
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int x = leftPos + BUTTON_X;
        int y = topPos + BUTTON_Y;
        if (button == 0 && mouseX >= x && mouseX < x + BUTTON_W
                && mouseY >= y && mouseY < y + BUTTON_H) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        SteamAutomatonMenu.BUTTON_CYCLE_MODE);
                playToggleClick();
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
