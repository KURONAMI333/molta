package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamDronePortBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.SteamDronePortMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.util.ARGB;

/**
 * Steam drone port screen: steam bar (12,26), cargo fluid bar (28,26),
 * 6x3 cargo grid (48,26)..(154,78), and a compact single-line linked-coordinate
 * readout at (48,15) when the port is in sender mode.
 */
public class SteamDronePortScreen extends AbstractSteamMachineScreen<SteamDronePortMenu> {
    private static final Identifier TEXTURE_DRONE_PORT =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_drone_port_gui.png");
    private static final int MACHINE_HEIGHT = 88;
    private static final int STEAM_X = 12;
    private static final int CARGO_X = 28;
    private static final int BAR_Y = 26;
    private static final int BAR_U = 176;
    private static final int LINK_X = 48;
    private static final int LINK_Y = 15;

    public SteamDronePortScreen(SteamDronePortMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 179);
        this.inventoryLabelY = 87;
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_DRONE_PORT;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? SteamDronePortBlockEntity.STEAM_CAPACITY_MB
                : SteamDronePortBlockEntity.CARGO_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        extractScreenBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos, topPos, 0, 0, imageWidth, MACHINE_HEIGHT, 256, 256);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), VANILLA_INVENTORY, leftPos, topPos + MACHINE_HEIGHT, 0, 131,
                imageWidth, imageHeight - MACHINE_HEIGHT, 256, 256);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        int steam = data.value(0);
        int cargo = data.value(1);
        boolean hasTarget = data.value(2) != 0;
        int targetX = data.value(3);
        int targetY = data.value(4);
        int targetZ = data.value(5);
        drawFluidBar(guiGraphics, mouseX, mouseY, STEAM_X, steam, barCapacity(0), "steam", true);
        drawFluidBar(guiGraphics, mouseX, mouseY, CARGO_X, cargo, barCapacity(1), "cargo", false);
        if (hasTarget) {
            guiGraphics.text(font, "→ " + targetX + ", " + targetY + ", " + targetZ,
                    leftPos + LINK_X, topPos + LINK_Y, LABEL_DIM_COLOR, true);
        }
    }

    private void drawFluidBar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int amount, int capacity,
            String roleKey, boolean steamBar) {
        if (steamBar) {
            drawBar(guiGraphics, leftPos + x, topPos + BAR_Y, BAR_U, amount, capacity);
        } else {
            // Cargo is a fluid, not steam: give its fill a cool liquid tint so the
            // two bars never read as the same gauge.
            drawTintedBar(guiGraphics, leftPos + x, topPos + BAR_Y, BAR_U, amount, capacity,
                    0.55F, 0.78F, 0.98F);
        }
        if (mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            MoltaFluidStack stack = null;
            SteamDronePortBlockEntity port = menu.port();
            if (port != null) {
                stack = steamBar ? port.getSteamTank().getFluidInTank(0) : port.getCargoFluidTank().getFluidInTank(0);
            }
            queueTooltip(fluidTooltip(stack, roleKey, amount, capacity));
        }
    }

    private void drawTintedBar(GuiGraphicsExtractor guiGraphics, int x, int y, int u, int amount, int capacity,
            float red, float green, float blue) {
        if (capacity > 0 && amount > 0) {
            int fill = Math.max(0, Math.min(BAR_H, Math.round(BAR_H * (amount / (float) capacity))));
            if (fill > 0) {
                guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), x, y + BAR_H - fill,
                        (float) u, (float) (BAR_H - fill), BAR_W, fill, 256, 256,
                        ARGB.colorFromFloat(1.0F, red, green, blue));
            }
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), x, y, BAR_OVERLAY_U, 0, BAR_W, BAR_H, 256, 256);
    }
}
