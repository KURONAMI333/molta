package com.kuronami.molta.client;

import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SteamBoilerBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamBoilerMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Steam boiler screen: fluid bars from {@link AbstractSteamMachineScreen} plus
 * the burn flame (sprite at 176,52, 14x14) scaled by the remaining burn fraction.
 */
public class SteamBoilerScreen extends AbstractSteamMachineScreen<SteamBoilerMenu> {
    private static final int FLAME_X = 56;
    private static final int FLAME_Y = 24;
    private static final int FLAME_U = 176;
    private static final int FLAME_V = 52;
    private static final int FLAME_SIZE = 14;
    private static final int OVERDRIVE_X = 76;
    private static final int OVERDRIVE_Y = 24;
    private static final int OVERDRIVE_SIZE = 14;

    public SteamBoilerScreen(SteamBoilerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? SteamBoilerBlockEntity.WATER_CAPACITY_MB
                : SteamBoilerBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        renderFluidBars(guiGraphics, mouseX, mouseY);
        drawFlame(guiGraphics);
        IntSplitContainerData toggleData = menu.data();
        if (toggleData != null) {
            drawOverdriveToggle(guiGraphics, OVERDRIVE_X, OVERDRIVE_Y, toggleData.value(4) != 0,
                    mouseX, mouseY);
        }
        // Container-output slot frame reuses the fuel-slot frame sprite.
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, leftPos + SteamBoilerMenu.SLOT_OUTPUT_X - 1,
                topPos + SteamBoilerMenu.SLOT_OUTPUT_Y - 1,
                SteamBoilerMenu.SLOT_FUEL_X - 1, SteamBoilerMenu.SLOT_FUEL_Y - 1, 18, 18, 256, 256);
    }

    private void drawFlame(GuiGraphicsExtractor guiGraphics) {
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        int burn = data.value(2);
        int duration = data.value(3);
        if (burn <= 0 || duration <= 0) {
            return;
        }
        int lit = Math.max(0, Math.min(FLAME_SIZE,
                Math.round(FLAME_SIZE * (burn / (float) duration))));
        if (lit <= 0) {
            return;
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, leftPos + FLAME_X, topPos + FLAME_Y + FLAME_SIZE - lit,
                FLAME_U, FLAME_V + FLAME_SIZE - lit, FLAME_SIZE, lit, 256, 256);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0 && mouseX >= leftPos + OVERDRIVE_X
                && mouseX < leftPos + OVERDRIVE_X + OVERDRIVE_SIZE
                && mouseY >= topPos + OVERDRIVE_Y && mouseY < topPos + OVERDRIVE_Y + OVERDRIVE_SIZE) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.getSoundManager().play(
                        MoltaSounds.valveTurn(1.35F, 0.55F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
