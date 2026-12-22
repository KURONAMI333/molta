package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.menu.MetalCrateMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Metal crate screen: the 176x222 crate plate (cast iron for single-page
 * crates, bronze for the two-page crate) with the page arrows drawn and
 * clickable only when the menu reports more than one page.
 */
public class MetalCrateScreen extends MoltaContainerScreen<MetalCrateMenu> {
    private static final Identifier CAST_IRON_TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/cast_iron_crate_gui.png");
    private static final Identifier BRONZE_TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/bronze_crate_gui.png");

    private static final int ARROW_SIZE = 10;
    private static final int PREV_ARROW_X = 120;
    private static final int NEXT_ARROW_X = 160;
    private static final int ARROW_Y = 6;
    private static final int ARROW_HOVER_COLOR = 0xFFFFFFFF;
    private static final int ARROW_DISABLED_COLOR = 0xFF6B6152;

    public MetalCrateScreen(MetalCrateMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 222);
        this.inventoryLabelY = 130;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        Identifier texture = menu.pageCount() == 1 ? CAST_IRON_TEXTURE : BRONZE_TEXTURE;
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), texture, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        guiGraphics.text(font, title, titleLabelX, titleLabelY, AbstractSteamMachineScreen.LABEL_COLOR, false);
        guiGraphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        if (menu.pageCount() > 1) {
            int page = menu.page();
            int lastPage = menu.pageCount() - 1;
            Component label = Component.literal((page + 1) + " / " + menu.pageCount());
            int prevColor = page <= 0 ? ARROW_DISABLED_COLOR
                    : inside(mouseX, mouseY, PREV_ARROW_X, ARROW_Y) ? ARROW_HOVER_COLOR
                            : AbstractSteamMachineScreen.LABEL_COLOR;
            int nextColor = page >= lastPage ? ARROW_DISABLED_COLOR
                    : inside(mouseX, mouseY, NEXT_ARROW_X, ARROW_Y) ? ARROW_HOVER_COLOR
                            : AbstractSteamMachineScreen.LABEL_COLOR;
            guiGraphics.text(font, "<", leftPos + PREV_ARROW_X + 1, topPos + ARROW_Y, prevColor, false);
            guiGraphics.text(font, ">", leftPos + NEXT_ARROW_X + 2, topPos + ARROW_Y, nextColor, false);
            guiGraphics.centeredText(font, label, leftPos + (PREV_ARROW_X + NEXT_ARROW_X + ARROW_SIZE) / 2,
                    topPos + ARROW_Y, AbstractSteamMachineScreen.LABEL_COLOR);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0 && menu.pageCount() > 1) {
            if (inside(mouseX, mouseY, PREV_ARROW_X, ARROW_Y)) {
                if (menu.page() > 0) {
                    sendButton(MetalCrateMenu.BUTTON_PREVIOUS_PAGE);
                }
                return true;
            }
            if (inside(mouseX, mouseY, NEXT_ARROW_X, ARROW_Y)) {
                if (menu.page() < menu.pageCount() - 1) {
                    sendButton(MetalCrateMenu.BUTTON_NEXT_PAGE);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu.pageCount() > 1 && scrollY != 0.0) {
            int page = menu.page();
            int lastPage = menu.pageCount() - 1;
            int target = scrollY > 0.0 ? page - 1 : page + 1;
            if (target >= 0 && target <= lastPage && target != page) {
                sendButton(target < page ? MetalCrateMenu.BUTTON_PREVIOUS_PAGE
                        : MetalCrateMenu.BUTTON_NEXT_PAGE);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
