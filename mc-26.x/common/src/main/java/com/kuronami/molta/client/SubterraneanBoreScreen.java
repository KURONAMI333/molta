package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SubterraneanBoreMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;


/**
 * Subterranean bore screen: steam bar (14,17, U176). No progress arrow;
 * drill and bedrock-band state are labelled in Jade and the goggles HUD.
 */
public class SubterraneanBoreScreen extends AbstractSteamMachineScreen<SubterraneanBoreMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/subterranean_bore_gui.png");
    private static final int STEAM_U = 176;

    public SubterraneanBoreScreen(SubterraneanBoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawBar(guiGraphics, leftPos + 14, topPos + 17, STEAM_U, data.value(0), barCapacity(0));
            if (mouseX >= leftPos + 14 && mouseX < leftPos + 14 + BAR_W
                    && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
                guiGraphics.setTooltipForNextFrame(font,
                        fluidTooltip(null, "steam", data.value(0), barCapacity(0)),
                        mouseX, mouseY);
            }
        }
        renderPressureReadout(guiGraphics, menu.bore(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }
}
