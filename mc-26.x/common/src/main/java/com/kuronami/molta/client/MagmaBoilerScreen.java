package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.MagmaBoilerBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.MagmaBoilerMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

public class MagmaBoilerScreen extends AbstractSteamMachineScreen<MagmaBoilerMenu> {
    private static final Identifier TEXTURE_MAGMA =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/magma_boiler_gui.png");
    private static final int WATER_U = 188;
    private static final int FUEL_U = 200;
    private static final int STEAM_U = 176;
    private static final int FLAME_X = 57;
    private static final int FLAME_Y = 35;
    private static final int FLAME_U = 176;
    private static final int FLAME_V = 52;
    private static final int FLAME_SIZE = 14;
    private static final int OVERDRIVE_X = 90;
    private static final int OVERDRIVE_Y = 24;
    private static final int OVERDRIVE_SIZE = 14;

    public MagmaBoilerScreen(MagmaBoilerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_MAGMA;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return switch (barIndex) {
            case 0 -> MagmaBoilerBlockEntity.WATER_CAPACITY_MB;
            case 1 -> MagmaBoilerBlockEntity.FUEL_CAPACITY_MB;
            default -> MagmaBoilerBlockEntity.STEAM_CAPACITY_MB;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        drawBar(guiGraphics, leftPos + 14, topPos + 17, WATER_U, data.value(0), barCapacity(0));
        drawBar(guiGraphics, leftPos + 34, topPos + 17, FUEL_U, data.value(1), barCapacity(1));
        drawBar(guiGraphics, leftPos + 118, topPos + 17, STEAM_U, data.value(2), barCapacity(2));
        if (mouseX >= leftPos + 14 && mouseX < leftPos + 24 && mouseY >= topPos + 17 && mouseY < topPos + 67) {
            guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "water", data.value(0), barCapacity(0)), mouseX, mouseY);
        } else if (mouseX >= leftPos + 34 && mouseX < leftPos + 44 && mouseY >= topPos + 17 && mouseY < topPos + 67) {
            guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "fuel", data.value(1), barCapacity(1)), mouseX, mouseY);
        } else if (mouseX >= leftPos + 118 && mouseX < leftPos + 128 && mouseY >= topPos + 17 && mouseY < topPos + 67) {
            guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "steam", data.value(2), barCapacity(2)), mouseX, mouseY);
        }
        drawFlame(guiGraphics, data);
        drawOverdriveToggle(guiGraphics, OVERDRIVE_X, OVERDRIVE_Y, data.value(5) != 0,
                mouseX, mouseY);
        // Container-output slot frame reuses the fuel-slot frame sprite.
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE_MAGMA, leftPos + MagmaBoilerMenu.SLOT_OUTPUT_X - 1,
                topPos + MagmaBoilerMenu.SLOT_OUTPUT_Y - 1,
                MagmaBoilerMenu.SLOT_FUEL_X - 1, MagmaBoilerMenu.SLOT_FUEL_Y - 1, 18, 18, 256, 256);
    }

    private void drawFlame(GuiGraphicsExtractor guiGraphics, IntSplitContainerData data) {
        int burn = data.value(3);
        int duration = data.value(4);
        if (burn <= 0 || duration <= 0) {
            return;
        }
        int lit = Math.max(0, Math.min(FLAME_SIZE, Math.round(FLAME_SIZE * (burn / (float) duration))));
        if (lit <= 0) {
            return;
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE_MAGMA, leftPos + FLAME_X, topPos + FLAME_Y + FLAME_SIZE - lit,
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
