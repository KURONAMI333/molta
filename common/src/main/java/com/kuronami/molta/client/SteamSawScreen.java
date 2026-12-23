package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamSawMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;

public class SteamSawScreen extends AbstractSteamMachineScreen<SteamSawMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_saw_gui.png");
    private static final int ARROW_X = 68;
    private static final int ARROW_Y = 35;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;
    private static final int GHOST_SLOT_X = SteamSawMenu.GHOST_SLOT_X;
    private static final int GHOST_SLOT_Y = SteamSawMenu.GHOST_SLOT_Y;

    public SteamSawScreen(SteamSawMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guiTexture() {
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
        return AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0),
                    AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.machine(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
        drawGhostSlot(guiGraphics);
    }

    private void drawGhostSlot(GuiGraphics guiGraphics) {
        int x = leftPos + GHOST_SLOT_X - 1;
        int y = topPos + GHOST_SLOT_Y - 1;
        guiGraphics.fill(x, y, x + 18, y + 18, 0xFF2A2118);
        guiGraphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF14181E);
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem()
                && hoveredSlot.x == GHOST_SLOT_X && hoveredSlot.y == GHOST_SLOT_Y) {
            guiGraphics.renderComponentTooltip(font,
                    List.of(Component.translatable("gui.molta.saw.stonecutting_target")), mouseX, mouseY);
        }
    }

    private void drawArrow(GuiGraphics guiGraphics, int progress, int effectiveTicks) {
        if (progress <= 0 || effectiveTicks <= 0) {
            return;
        }
        int width = Math.max(0, Math.min(ARROW_W,
                Math.round(ARROW_W * (progress / (float) effectiveTicks))));
        if (width <= 0) {
            return;
        }
        guiGraphics.blit(guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                width, ARROW_H, 256, 256);
    }
}
