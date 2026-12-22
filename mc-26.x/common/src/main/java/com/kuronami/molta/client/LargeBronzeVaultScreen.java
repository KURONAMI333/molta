package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.LargeBronzeVaultMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Large Bronze Vault screen: the 176x222 vault plate with the 9x6 page grid
 * and the player inventory band, plus the {@code < n/10 >} page switcher in
 * the top-right corner. Clicking an arrow sends the matching menu button.
 */
public class LargeBronzeVaultScreen extends MoltaContainerScreen<LargeBronzeVaultMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/large_bronze_vault_gui.png");

    private static final int ARROW_SIZE = 10;
    private static final int PREV_ARROW_X = 120;
    private static final int NEXT_ARROW_X = 160;
    private static final int ARROW_Y = 6;

    public LargeBronzeVaultScreen(LargeBronzeVaultMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 222);
        this.inventoryLabelY = 130;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        guiGraphics.text(font, title, titleLabelX, titleLabelY, AbstractSteamMachineScreen.LABEL_COLOR, false);
        guiGraphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        int page = menu.page();
        Component label = Component.literal((page + 1) + " / " + LargeBronzeVaultMenu.PAGE_COUNT);
        guiGraphics.text(font, "<", leftPos + PREV_ARROW_X + 1, topPos + ARROW_Y,
                AbstractSteamMachineScreen.LABEL_COLOR, false);
        guiGraphics.text(font, ">", leftPos + NEXT_ARROW_X + 2, topPos + ARROW_Y,
                AbstractSteamMachineScreen.LABEL_COLOR, false);
        guiGraphics.centeredText(font, label, leftPos + (PREV_ARROW_X + NEXT_ARROW_X + ARROW_SIZE) / 2,
                topPos + ARROW_Y, AbstractSteamMachineScreen.LABEL_COLOR);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0) {
            if (inside(mouseX, mouseY, PREV_ARROW_X, ARROW_Y)) {
                sendButton(LargeBronzeVaultMenu.BUTTON_PREVIOUS_PAGE);
                return true;
            }
            if (inside(mouseX, mouseY, NEXT_ARROW_X, ARROW_Y)) {
                sendButton(LargeBronzeVaultMenu.BUTTON_NEXT_PAGE);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y) {
        double localX = mouseX - leftPos;
        double localY = mouseY - topPos;
        return localX >= x && localX < x + ARROW_SIZE && localY >= y && localY < y + 11;
    }

    private void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            minecraft.getSoundManager().play(MoltaSounds.buttonClick());
        }
    }
}
