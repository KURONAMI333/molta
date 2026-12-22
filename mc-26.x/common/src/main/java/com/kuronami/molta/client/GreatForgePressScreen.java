package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.GreatForgePressBlockEntity;
import com.kuronami.molta.registry.menu.GreatForgePressMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Great forge press screen: {@code great_forge_press_gui.png} with the steam
 * well on the left filled by charge and the arrow shaft filled by progress.
 */
public class GreatForgePressScreen extends AbstractSteamMachineScreen<GreatForgePressMenu> {
    private static final Identifier TEXTURE_PRESS =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/great_forge_press_gui.png");
    private static final int ARROW_X = 104;
    private static final int ARROW_Y = 40;
    private static final int ARROW_W = 22;
    private static final int ARROW_H = 7;
    private static final int ARROW_FILL_COLOR = 0xFF9DB2C8;

    public GreatForgePressScreen(GreatForgePressMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_PRESS;
    }

    @Override
    protected int steamBarX() {
        return 14;
    }

    @Override
    protected int steamBarY() {
        return 18;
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
        return GreatForgePressBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        int steam = data.value(0);
        renderSteamBar(guiGraphics, mouseX, mouseY, steam,
                GreatForgePressBlockEntity.STEAM_CAPACITY_MB);
        int progress = data.value(1);
        int effectiveTicks = data.value(2);
        if (progress > 0 && effectiveTicks > 0) {
            int width = Math.max(0, Math.min(ARROW_W,
                    Math.round(ARROW_W * (progress / (float) effectiveTicks))));
            if (width > 0) {
                guiGraphics.fill(leftPos + ARROW_X, topPos + ARROW_Y,
                        leftPos + ARROW_X + width, topPos + ARROW_Y + ARROW_H, ARROW_FILL_COLOR);
            }
        }
        renderPressureReadout(guiGraphics, menu.press(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }
}
