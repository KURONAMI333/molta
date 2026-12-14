package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SubterraneanBoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Subterranean bore screen: steam bar (14,17, U176). No progress arrow;
 * remaining reserves are shown as a value tooltip on the steam bar cycle
 * via the synced percentage slot only in Jade, not here.
 */
public class SubterraneanBoreScreen extends AbstractSteamMachineScreen<SubterraneanBoreMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/subterranean_bore_gui.png");
    private static final int STEAM_U = 176;

    public SubterraneanBoreScreen(SubterraneanBoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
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
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawBar(guiGraphics, leftPos + 14, topPos + 17, STEAM_U, data.value(0), barCapacity(0));
            if (mouseX >= leftPos + 14 && mouseX < leftPos + 14 + BAR_W
                    && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
                guiGraphics.renderTooltip(font,
                        Component.literal(formatAmount(data.value(0), barCapacity(0))),
                        mouseX, mouseY);
            }
        }
        renderPressureReadout(guiGraphics, menu.bore(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }

    /** Remaining-reserve percentage label shown in Jade; kept off the GUI body. */
    public static String formatRemainingPct(int pct) {
        return String.format(Locale.ROOT, "%,d%%", pct);
    }
}
