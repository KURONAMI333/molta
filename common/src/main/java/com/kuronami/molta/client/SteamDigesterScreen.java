package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamDigesterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Steam digester screen: hybrid dark iron plate + vanilla lower inventory,
 * steam bar (14,17), input fluid bar (30,17), output fluid bar (126,17),
 * progress arrow (74,35), live BAR gauge, and required BAR readout (no prose).
 */
public class SteamDigesterScreen extends AbstractSteamMachineScreen<SteamDigesterMenu> {
    private static final ResourceLocation TEXTURE_DIGESTER =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_digester_gui.png");
    private static final int STEAM_U = 176;
    private static final int INPUT_U = 188;
    private static final int OUTPUT_U = 200;
    private static final int ARROW_X = 74;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;

    public SteamDigesterScreen(SteamDigesterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
        return TEXTURE_DIGESTER;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB
                : SteamDigesterBlockEntity.TANK_CAPACITY_MB;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawFluidBar(guiGraphics, mouseX, mouseY, 14, STEAM_U, data.value(0), barCapacity(0));
            drawFluidBar(guiGraphics, mouseX, mouseY, 30, INPUT_U, data.value(3),
                    SteamDigesterBlockEntity.TANK_CAPACITY_MB);
            drawFluidBar(guiGraphics, mouseX, mouseY, 126, OUTPUT_U, data.value(4),
                    SteamDigesterBlockEntity.TANK_CAPACITY_MB);
            drawArrow(guiGraphics, data.value(1), data.value(2));
            drawPressureRequirement(guiGraphics, data);
        }
        renderPressureReadout(guiGraphics, menu.digester(),
                data == null ? 0 : data.value(0), mouseX, mouseY);
    }

    private void drawPressureRequirement(GuiGraphics guiGraphics, IntSplitContainerData data) {
        float reqMin = data.value(6) / 10.0F;
        float reqMax = data.value(7) / 10.0F;
        String reqText = SteamPressureLogic.formatPressureRequirement(reqMin, reqMax);
        SteamPressureLogic.PressureGate[] gates = SteamPressureLogic.PressureGate.values();
        int ordinal = data.value(5);
        SteamPressureLogic.PressureGate gate = (ordinal >= 0 && ordinal < gates.length)
                ? gates[ordinal] : SteamPressureLogic.PressureGate.OK;
        int color = switch (gate) {
            case OK -> LABEL_DIM_COLOR;
            case TOO_LOW -> 0xFF9FB4CC;
            case TOO_HIGH -> 0xFFFF6B5E;
        };
        if (!reqText.isEmpty()) {
            int centerX = leftPos + 84;
            guiGraphics.drawString(font, reqText, centerX - font.width(reqText) / 2, topPos + 17, color, true);
        }
        if (gate != SteamPressureLogic.PressureGate.OK) {
            Component stateLabel = Component.translatable(gate == SteamPressureLogic.PressureGate.TOO_LOW
                    ? "gui.molta.pressure_gate.low"
                    : "gui.molta.pressure_gate.high");
            int centerX = leftPos + 85;
            guiGraphics.drawString(font, stateLabel, centerX - font.width(stateLabel) / 2,
                    topPos + 55, color, true);
        }
    }

    private void drawFluidBar(GuiGraphics guiGraphics, int mouseX, int mouseY, int x, int u,
            int amount, int capacity) {
        drawBar(guiGraphics, leftPos + x, topPos + 17, u, amount, capacity);
        if (mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W
                && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
            guiGraphics.renderTooltip(font, fluidTooltip(null,
                    u == STEAM_U ? "steam" : u == INPUT_U ? "fluid_in" : "fluid_out", amount, capacity),
                    mouseX, mouseY);
        }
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
