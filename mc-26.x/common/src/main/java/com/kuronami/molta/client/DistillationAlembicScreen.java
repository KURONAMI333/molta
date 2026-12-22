package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.DistillationAlembicBlockEntity;
import com.kuronami.molta.registry.menu.DistillationAlembicMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Distillation alembic screen: steam bar (14,17), input fluid bar (30,17),
 * output fluid bar (126,17), progress arrow (74,35, sprite 176,52).
 */
public class DistillationAlembicScreen extends AbstractSteamMachineScreen<DistillationAlembicMenu> {
    private static final Identifier TEXTURE_ALEMBIC =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/distillation_alembic_gui.png");
    private static final int STEAM_U = 176;
    private static final int INPUT_U = 188;
    private static final int OUTPUT_U = 200;
    private static final int ARROW_X = 74;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;

    public DistillationAlembicScreen(DistillationAlembicMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_ALEMBIC;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB
                : DistillationAlembicBlockEntity.TANK_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawFluidBar(guiGraphics, mouseX, mouseY, 14, STEAM_U, data.value(0), barCapacity(0));
            drawFluidBar(guiGraphics, mouseX, mouseY, 30, INPUT_U, data.value(3),
                    DistillationAlembicBlockEntity.TANK_CAPACITY_MB);
            drawFluidBar(guiGraphics, mouseX, mouseY, 126, OUTPUT_U, data.value(4),
                    DistillationAlembicBlockEntity.TANK_CAPACITY_MB);
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.alembic(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }

    private void drawFluidBar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int u,
            int amount, int capacity) {
        drawBar(guiGraphics, leftPos + x, topPos + 17, u, amount, capacity);
        if (mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W
                && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
            guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null,
                    u == STEAM_U ? "steam" : u == INPUT_U ? "fluid_in" : "fluid_out", amount, capacity),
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
