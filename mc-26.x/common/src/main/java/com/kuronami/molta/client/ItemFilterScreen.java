package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.ItemFilterMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Item filter screen: nine template slots, the inline buffer slot and a
 * whitelist/blacklist lever. The lever label and lamp show the current mode;
 * clicking it asks the menu to flip the mode on the server.
 */
public class ItemFilterScreen extends AbstractSteamMachineScreen<ItemFilterMenu> {
    private static final Identifier TEXTURE_FILTER =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/item_filter_gui.png");
    private static final int TOGGLE_X = 8;
    private static final int TOGGLE_Y = 48;
    private static final int BUFFER_X = 80;
    private static final int BUFFER_Y = 47;

    public ItemFilterScreen(ItemFilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_FILTER;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return 1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        boolean whitelist = menu.data() != null && menu.data().value(0) != 0;
        drawToggleSwitch(guiGraphics, TOGGLE_X, TOGGLE_Y, 14, 14, whitelist, mouseX, mouseY,
                Component.translatable("tooltip.molta.filter_mode"));
        guiGraphics.text(font,
                Component.translatable(whitelist ? "gui.molta.filter.whitelist" : "gui.molta.filter.blacklist"),
                leftPos + TOGGLE_X + 18, topPos + TOGGLE_Y + 4, LABEL_COLOR, false);
        if (mouseX >= leftPos + BUFFER_X && mouseX < leftPos + BUFFER_X + 16
                && mouseY >= topPos + BUFFER_Y && mouseY < topPos + BUFFER_Y + 16) {
            queueTooltip(Component.translatable("tooltip.molta.buffer_slot"));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int x = leftPos + TOGGLE_X;
        int y = topPos + TOGGLE_Y;
        if (button == 0 && mouseX >= x && mouseX < x + 14 && mouseY >= y && mouseY < y + 14) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ItemFilterMenu.BUTTON_TOGGLE_MODE);
                playToggleClick();
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
