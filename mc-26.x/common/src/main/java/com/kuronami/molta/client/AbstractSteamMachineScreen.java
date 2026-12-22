package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.registry.blockentity.AbstractSteamProcessingBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import com.kuronami.molta.transfer.MoltaFluidStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/**
 * Base screen for steam machines: 176x166, title and inventory labels only,
 * vertical fluid bars (sprite columns beside the main texture) with a numeric
 * hover tooltip. No explanatory text.
 */
public abstract class AbstractSteamMachineScreen<T extends AbstractContainerMenu> extends MoltaContainerScreen<T> {
    protected static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/steam_boiler_gui.png");

    /** JEI/EMI steampunk card atlas; its footer badges (v=72) double as profile icons. */
    protected static final Identifier CARD_TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/jei_molta.png");

    /** Vanilla player-inventory band drawn live under the machine plate (75..166). */
    protected static final Identifier VANILLA_INVENTORY =
            Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");

    protected static final int BAR_W = 10;
    protected static final int BAR_H = 50;
    protected static final int WATER_BAR_X = 16;
    protected static final int WATER_BAR_Y = 18;
    protected static final int WATER_U = 176;
    protected static final int STEAM_BAR_X = 96;
    protected static final int STEAM_BAR_Y = 18;
    protected static final int STEAM_U = 188;
    /** Tick-mark overlay sprite column (10x50 at u=224, v=0), drawn over every bar. */
    protected static final int BAR_OVERLAY_U = 224;

    /** Brass-cream label color, readable on the dark iron plate background. */
    protected static final int LABEL_COLOR = 0xFFE8DFC8;
    /** Pale copper secondary label color for dimmed values on the dark plate. */
    protected static final int LABEL_DIM_COLOR = 0xFFD8B878;

    private static final int GAUGE_SIZE = 14;
    private static final int GAUGE_GAP = 3;
    private static final int GAUGE_BEZEL = 0xFFB8843C;
    private static final int GAUGE_FACE_EDGE = 0xFF2A2118;
    private static final int GAUGE_FACE = 0xFF14181E;
    private static final int GAUGE_NEEDLE = 0xFFE8DFC8;

    /** Inner 16x16 origin of the three 18x18 upgrade-slot frames on every machine GUI. */
    protected static final int UPGRADE_SLOT_X = 151;
    protected static final int UPGRADE_SLOT_Y0 = 16;
    protected static final int UPGRADE_SLOT_Y1 = 35;
    protected static final int UPGRADE_SLOT_Y2 = 54;

    /** Tooltip lines queued during {@code extractBackground}; drawn in the tooltip phase so they stay on top. */
    protected List<Component> pendingTooltip;

    protected AbstractSteamMachineScreen(T menu, Inventory playerInventory, Component title) {
        this(menu, playerInventory, title, 166);
    }

    protected AbstractSteamMachineScreen(T menu, Inventory playerInventory, Component title, int imageHeight) {
        super(menu, playerInventory, title, 176, imageHeight);
        this.inventoryLabelY = 75;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        super.extractTooltip(guiGraphics, mouseX, mouseY);
        Slot hovered = moltaHoveredSlot(mouseX, mouseY);
        if (menu.getCarried().isEmpty() && hovered != null && !hovered.hasItem()
                && hovered.x == UPGRADE_SLOT_X
                && (hovered.y == UPGRADE_SLOT_Y0 || hovered.y == UPGRADE_SLOT_Y1 || hovered.y == UPGRADE_SLOT_Y2)) {
            pendingTooltip = List.of(Component.translatable("tooltip.molta.upgrade_slot"));
        }
        if (pendingTooltip != null) {
            guiGraphics.setTooltipForNextFrame(font,
                    pendingTooltip.stream().map(Component::getVisualOrderText).toList(),
                    DefaultTooltipPositioner.INSTANCE, mouseX, mouseY, true);
            pendingTooltip = null;
        }
    }

    /** Queues a tooltip from {@code extractBackground} to be drawn in the tooltip phase. */
    protected void queueTooltip(Component tooltip) {
        pendingTooltip = List.of(tooltip);
    }

    /** Synced fluid/burn values from the menu data. */
    protected abstract IntSplitContainerData syncedData();

    protected abstract int barCapacity(int barIndex);

    /** GUI texture for this screen. Defaults to the boiler texture. */
    protected Identifier guiTexture() {
        return TEXTURE;
    }

    /** Steam bar position (defaults to the boiler layout). */
    protected int steamBarX() {
        return STEAM_BAR_X;
    }

    protected int steamBarY() {
        return STEAM_BAR_Y;
    }

    protected int steamBarU() {
        return STEAM_U;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        guiGraphics.text(font, title, titleLabelX, titleLabelY, LABEL_COLOR, true);
        guiGraphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
    }

    /** Resets per-frame queued tooltips and draws the vanilla screen backdrop. */
    protected void extractScreenBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        pendingTooltip = null;
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        extractScreenBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos, topPos, 0, 0, imageWidth, 75, 256, 256);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), VANILLA_INVENTORY, leftPos, topPos + 75, 0, 131, imageWidth, 91, 256, 256);
    }

    /** Draws a vertical bar filled from the bottom by {@code amount}/{@code capacity}. */
    protected void drawBar(GuiGraphicsExtractor guiGraphics, int x, int y, int u, int amount, int capacity) {
        if (capacity > 0 && amount > 0) {
            int fill = Math.max(0, Math.min(BAR_H, Math.round(BAR_H * (amount / (float) capacity))));
            if (fill > 0) {
                // Sprite column is BAR_H tall starting at v=0; take its bottom {@code fill} rows.
                guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), x, y + BAR_H - fill, u, BAR_H - fill, BAR_W, fill, 256, 256);
            }
        }
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), x, y, BAR_OVERLAY_U, 0, BAR_W, BAR_H, 256, 256);
    }

    /**
     * Compact brass switch: dark iron housing, brass rim (brightened while
     * hovered), a vertical lever riding up when on, and a lamp that glows red
     * hot while on. Hovering queues the state tooltip.
     */
    protected void drawToggleSwitch(GuiGraphicsExtractor guiGraphics, int relX, int relY, int width,
            int height, boolean on, int mouseX, int mouseY, Component hoverLabel) {
        int x = leftPos + relX;
        int y = topPos + relY;
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        int rim = hovered ? 0xFFE8B54A : 0xFFB8843C;
        guiGraphics.fill(x, y, x + width, y + height, 0xFF2B2118);
        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, rim);
        guiGraphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFF1B1610);
        int trackX0 = x + width / 2 - 2;
        int trackX1 = x + width / 2 + 2;
        guiGraphics.fill(trackX0, y + 3, trackX1, y + height - 3, 0xFF0E0B08);
        int leverHeight = Math.max(3, height / 2 - 2);
        int leverY = on ? y + 3 : y + height - 3 - leverHeight;
        guiGraphics.fill(trackX0 - 1, leverY, trackX1 + 1, leverY + leverHeight,
                on ? 0xFFE3D7BE : 0xFF9A8A6B);
        int lampX = x + width - 5;
        int lampY = y + height - 5;
        guiGraphics.fill(lampX, lampY, lampX + 3, lampY + 3, on ? 0xFFFF5A3C : 0xFF3A2A1E);
        if (on) {
            guiGraphics.fill(lampX + 1, lampY + 1, lampX + 2, lampY + 2, 0xFFFFD98A);
        }
        if (hovered) {
            pendingTooltip = List.of(hoverLabel);
        }
    }

    protected void playToggleClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(MoltaSounds.buttonClick());
        }
    }

    protected void drawOverdriveToggle(GuiGraphicsExtractor guiGraphics, int relX, int relY, boolean on,
            int mouseX, int mouseY) {
        drawToggleSwitch(guiGraphics, relX, relY, 14, 14, on, mouseX, mouseY,
                Component.translatable(on ? "tooltip.molta.overdrive_on" : "tooltip.molta.overdrive_off"));
    }

    /** Draws only the steam bar (processing machines have no water tank). */
    protected void renderSteamBar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int steam, int capacity) {
        drawBar(guiGraphics, leftPos + steamBarX(), topPos + steamBarY(), steamBarU(), steam, capacity);
        if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            pendingTooltip = List.of(fluidTooltip(null, "steam", steam, capacity));
        }
    }

    protected void renderFluidBars(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        IntSplitContainerData data = syncedData();
        if (data == null) {
            return;
        }
        int water = data.value(0);
        int steam = data.value(1);
        drawBar(guiGraphics, leftPos + WATER_BAR_X, topPos + WATER_BAR_Y, WATER_U, water,
                barCapacity(0));
        drawBar(guiGraphics, leftPos + steamBarX(), topPos + steamBarY(), steamBarU(), steam,
                barCapacity(1));
        if (mouseX >= leftPos + WATER_BAR_X && mouseX < leftPos + WATER_BAR_X + BAR_W
                && mouseY >= topPos + WATER_BAR_Y && mouseY < topPos + WATER_BAR_Y + BAR_H) {
            pendingTooltip = List.of(fluidTooltip(null, "water", water, barCapacity(0)));
        } else if (mouseX >= leftPos + steamBarX() && mouseX < leftPos + steamBarX() + BAR_W
                && mouseY >= topPos + steamBarY() && mouseY < topPos + steamBarY() + BAR_H) {
            pendingTooltip = List.of(fluidTooltip(null, "steam", steam, barCapacity(1)));
        }
    }

    /**
     * Mini analog pressure gauge at the top-right header (right edge 7px from
     * the GUI edge, above the upgrade slots): brass bezel, dark dial face,
     * four band-color dots, a needle driven by the live BAR value, and the
     * numeric reading beside the dial. Hover shows only the band range, or
     * the regulator cap while a regulator feeds this machine.
     */
    protected void renderPressureReadout(GuiGraphicsExtractor guiGraphics,
            AbstractSteamProcessingBlockEntity machine, int syncedSteamMb, int mouseX, int mouseY) {
        if (machine == null) {
            return;
        }
        boolean superheated = machine.isClientSuperheatedSteam();
        SteamPressureLogic.Profile profile = machine.pressureProfile();
        // One source: the pressure the server computed for this machine.
        double bar = machine.displayPressureBar();
        SteamPressureLogic.Band band = SteamPressureLogic.classify(bar, profile, superheated);
        int color = bandColor(band);
        String text = String.format(Locale.ROOT, "%.1f BAR ×%.1f", bar,
                SteamPressureLogic.speedMultiplier(band, profile, bar, superheated));
        int blockWidth = GAUGE_SIZE + GAUGE_GAP + font.width(text);
        int x = leftPos + imageWidth - 7 - blockWidth;
        int y = topPos + 3;
        drawMiniGauge(guiGraphics, x, y, bar, band);
        guiGraphics.text(font, text, x + GAUGE_SIZE + GAUGE_GAP, y + 3, color, true);
        if (mouseX >= x && mouseX < x + blockWidth && mouseY >= y && mouseY < y + GAUGE_SIZE) {
            double cap = machine.clientRegulatorCapBar();
            String tip;
            if (cap > 0.0) {
                tip = String.format(Locale.ROOT, "CAP %.1f BAR", cap);
            } else {
                tip = SteamPressureLogic.rangeLabel(profile, superheated);
            }
            pendingTooltip = List.of(Component.literal(tip));
        }
    }

    /** Band color brightened for the dark iron plate. */
    private static int bandColor(SteamPressureLogic.Band band) {
        return switch (band) {
            case LOW -> 0xFF9FB4CC;
            case OPTIMAL -> 0xFF7BC96F;
            case HIGH -> 0xFFFFB347;
            case OVERPRESSURE -> 0xFFFF6B5E;
        };
    }

    private void drawMiniGauge(GuiGraphicsExtractor guiGraphics, int x, int y, double bar,
            SteamPressureLogic.Band band) {
        guiGraphics.fill(x, y, x + GAUGE_SIZE, y + GAUGE_SIZE, GAUGE_BEZEL);
        guiGraphics.fill(x + 1, y + 1, x + GAUGE_SIZE - 1, y + GAUGE_SIZE - 1, GAUGE_FACE_EDGE);
        guiGraphics.fill(x + 2, y + 2, x + GAUGE_SIZE - 2, y + GAUGE_SIZE - 2, GAUGE_FACE);
        int cx = x + GAUGE_SIZE / 2;
        int cy = y + GAUGE_SIZE / 2;
        double[] dotSpots = {0.125, 0.375, 0.625, 0.875};
        SteamPressureLogic.Band[] dotBands = {
                SteamPressureLogic.Band.LOW, SteamPressureLogic.Band.OPTIMAL,
                SteamPressureLogic.Band.HIGH, SteamPressureLogic.Band.OVERPRESSURE};
        for (int i = 0; i < dotSpots.length; i++) {
            double angle = SteamGaugeMath.MIN_ANGLE_DEG + dotSpots[i] * SteamGaugeMath.SWEEP_DEG;
            int px = cx + (int) Math.round(4.0 * SteamGaugeMath.dx(angle));
            int py = cy + (int) Math.round(4.0 * SteamGaugeMath.dy(angle));
            guiGraphics.fill(px, py, px + 1, py + 1, bandColor(dotBands[i]));
        }
        double angle = SteamGaugeMath.needleAngleDeg(bar);
        double dx = SteamGaugeMath.dx(angle);
        double dy = SteamGaugeMath.dy(angle);
        int tipX = cx;
        int tipY = cy;
        for (int step = 1; step <= 5; step++) {
            tipX = cx + (int) Math.round(step * dx);
            tipY = cy + (int) Math.round(step * dy);
            guiGraphics.fill(tipX, tipY, tipX + 1, tipY + 1, GAUGE_NEEDLE);
        }
        guiGraphics.fill(tipX, tipY, tipX + 1, tipY + 1, bandColor(band));
        guiGraphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, GAUGE_BEZEL);
    }

    protected static String formatAmount(int amount, int capacity) {
        return String.format(Locale.ROOT, "%,d / %,d mB", amount, capacity);
    }

    /**
     * One fluid-bar hover line: the fluid's display name when the stack is
     * known, else the bar's role name, then {@code current / max mB}.
     */
    protected static Component fluidTooltip(@Nullable MoltaFluidStack fluid, String roleKey,
            int amount, int capacity) {
        Component name = fluid != null && !fluid.isEmpty()
                ? fluid.getHoverName()
                : Component.translatable("tooltip.molta.role." + roleKey);
        return Component.translatable("tooltip.molta.fluid_bar", name,
                String.format(Locale.ROOT, "%,d", amount),
                String.format(Locale.ROOT, "%,d", capacity));
    }
}
