package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.CastingStamperMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Casting stamper screen: steam bar (14,17), molten bar (38,17),
 * progress arrow (84,35, sprite 176,52).
 */
public class CastingStamperScreen extends AbstractSteamMachineScreen<CastingStamperMenu> {
    private static final Identifier TEXTURE_STAMPER =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/casting_stamper_gui.png");
    private static final int ARROW_X = 84;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;
    private static final int MOLTEN_BAR_X = 38;
    private static final int BAR_Y = 17;
    private static final int MOLTEN_U = 188;
    private static final int CAPACITY = 4000;

    public CastingStamperScreen(CastingStamperMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_STAMPER;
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
            drawBar(guiGraphics, leftPos + MOLTEN_BAR_X, topPos + BAR_Y, MOLTEN_U, data.value(3), CAPACITY);
            if (mouseX >= leftPos + MOLTEN_BAR_X && mouseX < leftPos + MOLTEN_BAR_X + BAR_W
                    && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
                guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, "molten", data.value(3), CAPACITY),
                        mouseX, mouseY);
            }
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.stamper(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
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
