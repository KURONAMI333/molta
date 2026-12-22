package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.blockentity.FluidBottlerBlockEntity;
import com.kuronami.molta.registry.menu.FluidBottlerMenu;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluids;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Fluid bottler screen: steam bar (12,18), fluid bar (28,18), progress arrow
 * (80,36, sprite 176,52), and a fill/drain toggle switch (84,17).
 */
public class FluidBottlerScreen extends AbstractSteamMachineScreen<FluidBottlerMenu> {
    private static final Identifier TEXTURE_BOTTLER =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/fluid_bottler_gui.png");
    private static final int STEAM_X = 12;
    private static final int FLUID_X = 28;
    private static final int BAR_Y = 18;
    private static final int BAR_U = 176;
    private static final int ARROW_X = 80;
    private static final int ARROW_Y = 36;
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 52;
    private static final int ARROW_W = 23;
    private static final int ARROW_H = 17;
    private static final int TOGGLE_X = 84;
    private static final int TOGGLE_Y = 17;
    private static final int TOGGLE_SIZE = 14;

    public FluidBottlerScreen(FluidBottlerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_BOTTLER;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return barIndex == 0 ? AbstractSteamProcessingBlockEntity.STEAM_CAPACITY_MB
                : FluidBottlerBlockEntity.TANK_CAPACITY_MB;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        IntSplitContainerData data = menu.data();
        if (data != null) {
            int steam = data.value(0);
            int fluid = data.value(1);
            int progress = data.value(2);
            int effectiveTicks = data.value(3);
            boolean drainMode = data.value(4) != 0;
            drawArrow(guiGraphics, progress, effectiveTicks);
            drawToggleSwitch(guiGraphics, TOGGLE_X, TOGGLE_Y, TOGGLE_SIZE, TOGGLE_SIZE, drainMode,
                    mouseX, mouseY, Component.translatable(drainMode
                            ? "tooltip.molta.bottler_drain_mode" : "tooltip.molta.bottler_fill_mode"));
            renderPressureReadout(guiGraphics, menu.bottler(), steam, mouseX, mouseY);
            drawFluidBar(guiGraphics, mouseX, mouseY, STEAM_X, steam, barCapacity(0), "steam");
            drawFluidBar(guiGraphics, mouseX, mouseY, FLUID_X, fluid, barCapacity(1),
                    fluidRoleKey(drainMode ? "fluid_out" : "fluid_in"));
        } else {
            renderPressureReadout(guiGraphics, menu.bottler(), 0, mouseX, mouseY);
        }
    }

    private void drawFluidBar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int x, int amount, int capacity,
            String roleKey) {
        drawBar(guiGraphics, leftPos + x, topPos + BAR_Y, BAR_U, amount, capacity);
        if (mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            queueTooltip(fluidTooltip(null, roleKey, amount, capacity));
        }
    }

    /** Shows water when the tank holds water, otherwise the mode's role. */
    private String fluidRoleKey(String fallback) {
        FluidBottlerBlockEntity bottler = menu.bottler();
        if (bottler != null) {
            MoltaFluidStack stack = bottler.getFluidTank().getFluidInTank(0);
            if (!stack.isEmpty() && stack.getFluid() == Fluids.WATER) {
                return "water";
            }
        }
        return fallback;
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int x = leftPos + TOGGLE_X;
        int y = topPos + TOGGLE_Y;
        if (button == 0 && mouseX >= x && mouseX < x + TOGGLE_SIZE
                && mouseY >= y && mouseY < y + TOGGLE_SIZE) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        FluidBottlerMenu.BUTTON_TOGGLE_MODE);
                playToggleClick();
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
