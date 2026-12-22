package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.kuronami.molta.registry.menu.HighPressureBoilerMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * High-pressure boiler screen: water bar (14,17), steam bar (118,17), burn
 * flame (57,35, sprite 176,52). Clicking the mode icon above the fuel slot
 * toggles normal/superheated steam. No explanatory text.
 */
public class HighPressureBoilerScreen extends AbstractSteamMachineScreen<HighPressureBoilerMenu> {
    private static final Identifier TEXTURE_BOILER =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/high_pressure_boiler_gui.png");
    private static final int WATER_U = 188;
    private static final int STEAM_U = 176;
    private static final int FLAME_X = 57;
    private static final int FLAME_Y = 35;
    private static final int FLAME_U = 176;
    private static final int FLAME_V = 52;
    private static final int FLAME_SIZE = 14;
    private static final int TOGGLE_X = 61;
    private static final int TOGGLE_Y = 36;
    private static final int TOGGLE_W = 11;
    private static final int TOGGLE_H = 13;
    private static final int OVERDRIVE_X = 92;
    private static final int OVERDRIVE_Y = 24;
    private static final int OVERDRIVE_SIZE = 14;

    public HighPressureBoilerScreen(HighPressureBoilerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_BOILER;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? HighPressureBoilerBlockEntity.WATER_CAPACITY_MB
                : HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawBar(guiGraphics, leftPos + 14, topPos + 17, WATER_U, data.value(0),
                    HighPressureBoilerBlockEntity.WATER_CAPACITY_MB);
            drawBar(guiGraphics, leftPos + 118, topPos + 17, STEAM_U, data.value(1),
                    HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB);
            if (mouseX >= leftPos + 14 && mouseX < leftPos + 24
                    && mouseY >= topPos + 17 && mouseY < topPos + 67) {
                guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "water", data.value(0),
                        HighPressureBoilerBlockEntity.WATER_CAPACITY_MB), mouseX, mouseY);
            } else if (mouseX >= leftPos + 118 && mouseX < leftPos + 128
                    && mouseY >= topPos + 17 && mouseY < topPos + 67) {
                guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "superheated_steam", data.value(1),
                        HighPressureBoilerBlockEntity.STEAM_CAPACITY_MB), mouseX, mouseY);
            }
            drawFlame(guiGraphics, data);
            boolean superheated = menu.mode() != 0;
            drawToggleSwitch(guiGraphics, TOGGLE_X, TOGGLE_Y, TOGGLE_W, TOGGLE_H, superheated,
                    mouseX, mouseY, Component.translatable(superheated
                            ? "tooltip.molta.superheat_on" : "tooltip.molta.superheat_off"));
            drawOverdriveToggle(guiGraphics, OVERDRIVE_X, OVERDRIVE_Y, data.value(5) != 0,
                    mouseX, mouseY);
            // Container-output slot frame reuses the fuel-slot frame sprite.
            guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE_BOILER, leftPos + HighPressureBoilerMenu.SLOT_OUTPUT_X - 1,
                    topPos + HighPressureBoilerMenu.SLOT_OUTPUT_Y - 1,
                    HighPressureBoilerMenu.SLOT_FUEL_X - 1, HighPressureBoilerMenu.SLOT_FUEL_Y - 1, 18, 18, 256, 256);
        }
    }

    private void drawFlame(GuiGraphicsExtractor guiGraphics, IntSplitContainerData data) {
        int burn = data.value(2);
        int duration = data.value(3);
        if (burn <= 0 || duration <= 0) {
            return;
        }
        int lit = Math.max(0, Math.min(FLAME_SIZE, Math.round(FLAME_SIZE * (burn / (float) duration))));
        if (lit <= 0) {
            return;
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE_BOILER, leftPos + FLAME_X, topPos + FLAME_Y + FLAME_SIZE - lit,
                FLAME_U, FLAME_V + FLAME_SIZE - lit, FLAME_SIZE, lit, 256, 256);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0 && mouseX >= leftPos + TOGGLE_X && mouseX < leftPos + TOGGLE_X + TOGGLE_W
                && mouseY >= topPos + TOGGLE_Y && mouseY < topPos + TOGGLE_Y + TOGGLE_H) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.getSoundManager().play(
                        MoltaSounds.valveTurn(1.35F, 0.55F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                return true;
            }
        }
        if (button == 0 && mouseX >= leftPos + OVERDRIVE_X
                && mouseX < leftPos + OVERDRIVE_X + OVERDRIVE_SIZE
                && mouseY >= topPos + OVERDRIVE_Y && mouseY < topPos + OVERDRIVE_Y + OVERDRIVE_SIZE) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.getSoundManager().play(
                        MoltaSounds.valveTurn(1.35F, 0.55F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
