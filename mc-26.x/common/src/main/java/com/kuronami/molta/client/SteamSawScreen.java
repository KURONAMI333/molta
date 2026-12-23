package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamSawMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class SteamSawScreen extends AbstractSteamMachineScreen<SteamSawMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_saw_gui.png");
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
        return AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            renderSteamBar(guiGraphics, mouseX, mouseY, data.value(0),
                    AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB);
            drawArrow(guiGraphics, data.value(1), data.value(2));
        }
        renderPressureReadout(guiGraphics, menu.machine(), menu.data() == null ? 0 : menu.data().value(0), mouseX, mouseY);
        drawGhostSlot(guiGraphics);
        if (menu.getCarried().isEmpty()
                && !menu.slots.get(SteamSawMenu.GHOST_SLOT_INDEX).hasItem()
                && mouseX >= leftPos + GHOST_SLOT_X && mouseX < leftPos + GHOST_SLOT_X + 18
                && mouseY >= topPos + GHOST_SLOT_Y && mouseY < topPos + GHOST_SLOT_Y + 18) {
            queueTooltip(Component.translatable("gui.molta.saw.stonecutting_target"));
        }
    }

    private void drawGhostSlot(GuiGraphicsExtractor guiGraphics) {
        int x = leftPos + GHOST_SLOT_X - 1;
        int y = topPos + GHOST_SLOT_Y - 1;
        guiGraphics.fill(x, y, x + 18, y + 18, 0xFF2A2118);
        guiGraphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF14181E);
    }

    private void drawArrow(GuiGraphicsExtractor guiGraphics, int progress, int effectiveTicks) {
        if (progress <= 0 || effectiveTicks <= 0) {
            return;
        }
        int width = Math.max(0, Math.min(ARROW_W,
                Math.round(ARROW_W * (progress / (float) effectiveTicks))));
        if (width <= 0) {
            return;
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                width, ARROW_H, 256, 256);
    }
}
