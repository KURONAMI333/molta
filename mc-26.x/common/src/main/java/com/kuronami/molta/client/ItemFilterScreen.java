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
    private static final int PRIORITY_TOGGLE_X = 100;
    private static final int PRIORITY_TOGGLE_Y = 48;
    private static final int STOCK_TOGGLE_X = 100;
    private static final int STOCK_TOGGLE_Y = 63;
    private static final int SMALL_TOGGLE_W = 12;
    private static final int SMALL_TOGGLE_H = 12;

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
        int priority = menu.data() != null ? menu.data().value(1) : 0;
        Component priorityLabel = priorityLabel(priority);
        drawToggleSwitch(guiGraphics, PRIORITY_TOGGLE_X, PRIORITY_TOGGLE_Y, SMALL_TOGGLE_W, SMALL_TOGGLE_H,
                priority > 0, mouseX, mouseY, priorityLabel);
        guiGraphics.text(font, priorityLabel,
                leftPos + PRIORITY_TOGGLE_X + 14, topPos + PRIORITY_TOGGLE_Y + 2, LABEL_COLOR, false);
        int stockLimit = menu.data() != null ? menu.data().value(2) : 0;
        Component stockLabel = stockLabel(stockLimit);
        drawToggleSwitch(guiGraphics, STOCK_TOGGLE_X, STOCK_TOGGLE_Y, SMALL_TOGGLE_W, SMALL_TOGGLE_H,
                stockLimit > 0, mouseX, mouseY, stockLabel);
        guiGraphics.text(font, stockLabel,
                leftPos + STOCK_TOGGLE_X + 14, topPos + STOCK_TOGGLE_Y + 2, LABEL_COLOR, false);
        if (mouseX >= leftPos + BUFFER_X && mouseX < leftPos + BUFFER_X + 16
                && mouseY >= topPos + BUFFER_Y && mouseY < topPos + BUFFER_Y + 16) {
            queueTooltip(Component.translatable("tooltip.molta.buffer_slot"));
        }
    }

    private static Component priorityLabel(int priority) {
        if (priority > 0) {
            return Component.translatable("gui.molta.filter.priority_high");
        }
        if (priority < 0) {
            return Component.translatable("gui.molta.filter.priority_low");
        }
        return Component.translatable("gui.molta.filter.priority_normal");
    }

    private static Component stockLabel(int stockLimit) {
        if (stockLimit > 0) {
            return Component.translatable("gui.molta.filter.stock_limit", stockLimit);
        }
        return Component.translatable("gui.molta.filter.stock_unlimited");
    }

    private boolean isOver(double mouseX, double mouseY, int relX, int relY, int width, int height) {
        int x = leftPos + relX;
        int y = topPos + relY;
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0) {
            if (isOver(mouseX, mouseY, TOGGLE_X, TOGGLE_Y, 14, 14)) {
                sendButton(ItemFilterMenu.BUTTON_TOGGLE_MODE);
                return true;
            }
            if (isOver(mouseX, mouseY, PRIORITY_TOGGLE_X, PRIORITY_TOGGLE_Y, SMALL_TOGGLE_W, SMALL_TOGGLE_H)) {
                sendButton(ItemFilterMenu.BUTTON_CYCLE_PRIORITY);
                return true;
            }
            if (isOver(mouseX, mouseY, STOCK_TOGGLE_X, STOCK_TOGGLE_Y, SMALL_TOGGLE_W, SMALL_TOGGLE_H)) {
                sendButton(ItemFilterMenu.BUTTON_CYCLE_STOCK);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            playToggleClick();
        }
    }
}
