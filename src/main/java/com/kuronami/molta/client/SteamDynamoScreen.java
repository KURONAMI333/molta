package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamDynamoMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Steam dynamo screen: steam bar (14,17, U176, capacity 4000 mB) and energy
 * bar (118,17, U188, capacity 64000 FE, tooltip in FE).
 */
public class SteamDynamoScreen extends AbstractSteamMachineScreen<SteamDynamoMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_dynamo_gui.png");
    private static final int STEAM_U = 176;
    private static final int ENERGY_U = 188;
    private static final int ENERGY_X = 118;

    public SteamDynamoScreen(SteamDynamoMenu menu, Inventory playerInventory, Component title) {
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
        return barIndex == 0 ? AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB
                : SteamDynamoBlockEntity.ENERGY_CAPACITY_FE;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            drawBar(guiGraphics, leftPos + 14, topPos + 17, STEAM_U, data.value(0), barCapacity(0));
            drawBar(guiGraphics, leftPos + ENERGY_X, topPos + 17, ENERGY_U, data.value(1), barCapacity(1));
            if (mouseX >= leftPos + 14 && mouseX < leftPos + 14 + BAR_W
                    && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
                guiGraphics.renderTooltip(font,
                        Component.literal(formatAmount(data.value(0), barCapacity(0))),
                        mouseX, mouseY);
            } else if (mouseX >= leftPos + ENERGY_X && mouseX < leftPos + ENERGY_X + BAR_W
                    && mouseY >= topPos + 17 && mouseY < topPos + 17 + BAR_H) {
                guiGraphics.renderTooltip(font,
                        Component.literal(formatEnergy(data.value(1), barCapacity(1))),
                        mouseX, mouseY);
            }
        }
        renderPressureReadout(guiGraphics, menu.dynamo(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
    }

    public static String formatEnergy(int amount, int capacity) {
        return String.format(Locale.ROOT, "%,d / %,d FE", amount, capacity);
    }
}
