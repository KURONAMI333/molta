package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.AlloyMixerMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Alloy mixer screen: steam bar (14,17), input bars (44,17)/(64,17),
 * output bar (116,17), progress arrow (84,35, sprite 176,52).
 */
public class AlloyMixerScreen extends AbstractSteamMachineScreen<AlloyMixerMenu> {
    private static final Identifier TEXTURE_MIXER =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/alloy_mixer_gui.png");
    private static final int ARROW_X = 84;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;
    private static final int A_BAR_X = 44;
    private static final int B_BAR_X = 64;
    private static final int OUTPUT_BAR_X = 116;
    private static final int BAR_Y = 17;
    private static final int MOLTEN_U = 188;
    private static final int CAPACITY = 4000;

    public AlloyMixerScreen(AlloyMixerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_MIXER;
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
        return CAPACITY;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0), CAPACITY);
            drawFluidBar(guiGraphics, mouseX, mouseY, A_BAR_X, data.value(3));
            drawFluidBar(guiGraphics, mouseX, mouseY, B_BAR_X, data.value(4));
            drawFluidBar(guiGraphics, mouseX, mouseY, OUTPUT_BAR_X, data.value(5));
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.mixer(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }

    private void drawFluidBar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int amount) {
        drawBar(guiGraphics, leftPos + x, topPos + BAR_Y, MOLTEN_U, amount, CAPACITY);
        if (mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "molten", amount, CAPACITY),
                    mouseX, mouseY);
        }
    }

    private void drawArrow(GuiGraphicsExtractor guiGraphics, int progress, int effectiveTicks) {
        if (progress <= 0 || effectiveTicks <= 0) {
            return;
        }
        int width = Math.max(0, Math.min(ARROW_W,
                Math.round(ARROW_W * (progress / (float) effectiveTicks))));
        if (width <= 0) {
            return;
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                width, ARROW_H, 256, 256);
    }
}
