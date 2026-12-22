package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamPumpBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamPumpMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class SteamPumpScreen extends AbstractSteamMachineScreen<SteamPumpMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_pump_gui.png");
    private static final int OUTPUT_BAR_X = 112;
    private static final int OUTPUT_BAR_Y = 17;
    private static final int WATER_U = 188;
    private static final int LAVA_U = 200;

    public SteamPumpScreen(SteamPumpMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE;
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
        return barIndex == 1 ? SteamPumpBlockEntity.OUTPUT_CAPACITY_MB
                : AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0),
                    AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            int outputU = data.value(2) == 1 ? LAVA_U : WATER_U;
            drawBar(guiGraphics, leftPos + OUTPUT_BAR_X, topPos + OUTPUT_BAR_Y, outputU, data.value(1),
                    SteamPumpBlockEntity.OUTPUT_CAPACITY_MB);
            if (mouseX >= leftPos + OUTPUT_BAR_X && mouseX < leftPos + OUTPUT_BAR_X + BAR_W
                    && mouseY >= topPos + OUTPUT_BAR_Y && mouseY < topPos + OUTPUT_BAR_Y + BAR_H) {
                guiGraphics.setTooltipForNextFrame(font, fluidTooltip(null, data.value(2) == 1 ? "lava" : "water",
                        data.value(1), SteamPumpBlockEntity.OUTPUT_CAPACITY_MB), mouseX, mouseY);
            }
        }
        renderPressureReadout(guiGraphics, menu.machine(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }
}
