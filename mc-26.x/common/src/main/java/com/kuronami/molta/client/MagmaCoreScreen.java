package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.MagmaCoreThermalLogic;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Magma Core screen: five vertical bars from {@code magma_core_gui.png}
 * (x = 14/30/46/136/154, y = 20, height 50) showing water, geothermal fuel,
 * coolant, superheated steam output and core temperature. Every bar has a
 * labelled hover tooltip; the temperature bar blinks while the core is
 * scrammed. Labels and values only, no explanatory text.
 */
public class MagmaCoreScreen extends AbstractSteamMachineScreen<MagmaCoreMenu> {
    private static final Identifier TEXTURE_CORE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/gui/magma_core_gui.png");

    private static final int BAR_Y = 20;
    private static final int[] BAR_X = {14, 30, 46, 136, 154};
    private static final int U_GOLD = 176;
    private static final int U_BLUE = 188;
    private static final int U_ORANGE = 200;
    private static final int U_CYAN = 212;
    private static final int[] BAR_U = {U_BLUE, U_GOLD, U_CYAN, U_ORANGE, U_GOLD};
    private static final int TEMP_BAR = 4;

    /** Upper machine chamber of the 197px-tall plate; the inventory band follows it. */
    private static final int CHAMBER_H = 106;
    /** Vertical forge arrow under the input row: lit sprite at (188, 54), 14x15. */
    private static final int ARROW_X = 87;
    private static final int ARROW_Y = 46;
    private static final int ARROW_U = 188;
    private static final int ARROW_V = 54;
    private static final int ARROW_W = 14;
    private static final int ARROW_H = 15;
    /** Compact coolant throttle button aligned below the three supply bars (empty strip y=83..103). */
    private static final int THROTTLE_X = 14;
    private static final int THROTTLE_Y = 86;
    private static final int THROTTLE_W = 42;
    private static final int THROTTLE_H = 15;
    /** Right edge for the overclock status tag, aligned with the temperature bar. */
    private static final int OVERCLOCK_RIGHT_X = 164;

    public MagmaCoreScreen(MagmaCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 197);
        this.inventoryLabelY = 106;
    }

    @Override
    protected Identifier guiTexture() {
        return TEXTURE_CORE;
    }

    @Override
    protected IntSplitContainerData syncedData() {
        return menu.data();
    }

    @Override
    protected int barCapacity(int barIndex) {
        return switch (barIndex) {
            case 0 -> MagmaCoreBlockEntity.WATER_CAPACITY_MB;
            case 1 -> MagmaCoreBlockEntity.FUEL_CAPACITY_MB;
            case 2 -> MagmaCoreBlockEntity.COOLANT_CAPACITY_MB;
            case 3 -> MagmaCoreBlockEntity.OUTPUT_CAPACITY_MB;
            default -> 2100;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        extractScreenBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), guiTexture(), leftPos, topPos, 0, 0, imageWidth, CHAMBER_H, 256, 256);
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), VANILLA_INVENTORY, leftPos, topPos + CHAMBER_H, 0, 131, imageWidth, 91, 256, 256);
        IntSplitContainerData data = menu.data();
        if (data == null) {
            return;
        }
        int state = data.value(5);
        int[] amounts = {data.value(0), data.value(1), data.value(2), data.value(3), data.value(4)};
        for (int i = 0; i < BAR_X.length; i++) {
            if (i == TEMP_BAR && state == MagmaCoreBlockEntity.STATE_SCRAM
                    && (System.currentTimeMillis() / 500) % 2 == 0) {
                continue;
            }
            drawBar(guiGraphics, leftPos + BAR_X[i], topPos + BAR_Y, BAR_U[i], amounts[i], barCapacity(i));
        }
        drawForgeProgress(guiGraphics, data);
        drawThrottleButton(guiGraphics, mouseX, mouseY, menu.throttle());
        drawOverclockIndicator(guiGraphics, data.value(4), state);
        for (int i = 0; i < BAR_X.length; i++) {
            int x = leftPos + BAR_X[i];
            if (mouseX >= x && mouseX < x + BAR_W && mouseY >= topPos + BAR_Y
                    && mouseY < topPos + BAR_Y + BAR_H) {
                Component label = barLabel(i, amounts[i], barCapacity(i), data.value(8));
                pendingTooltip = i == TEMP_BAR
                        ? List.of(label, Component.translatable("tooltip.molta.core_temperature_band", "1550", "1700"))
                        : List.of(label);
                break;
            }
        }
    }

    private void drawThrottleButton(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY,
            MagmaCoreThermalLogic.CoolantThrottle throttle) {
        int x = leftPos + THROTTLE_X;
        int y = topPos + THROTTLE_Y;
        boolean hovered = mouseX >= x && mouseX < x + THROTTLE_W
                && mouseY >= y && mouseY < y + THROTTLE_H;
        guiGraphics.fill(x, y, x + THROTTLE_W, y + THROTTLE_H, 0xFF2B2118);
        guiGraphics.fill(x + 1, y + 1, x + THROTTLE_W - 1, y + THROTTLE_H - 1,
                hovered ? 0xFFE8B54A : 0xFFB8843C);
        guiGraphics.fill(x + 2, y + 2, x + THROTTLE_W - 2, y + THROTTLE_H - 2, 0xFF1B1610);
        String percent = throttlePercentText(throttle);
        guiGraphics.centeredText(font, percent, x + THROTTLE_W / 2, y + 4, throttleColor(throttle));
        if (hovered) {
            pendingTooltip = List.of(Component.translatable("gui.molta.magma_core.throttle." + throttle.key()));
        }
    }

    private void drawOverclockIndicator(GuiGraphicsExtractor guiGraphics, int temperatureK, int state) {
        if (state == MagmaCoreBlockEntity.STATE_SCRAM
                || temperatureK <= MagmaCoreThermalLogic.BAND_MAX_K) {
            return;
        }
        Component label = Component.translatable("gui.molta.magma_core.overclock_active");
        int textWidth = font.width(label);
        int minX = leftPos + THROTTLE_X + THROTTLE_W + 6;
        int x = Math.max(minX, leftPos + OVERCLOCK_RIGHT_X - textWidth);
        int y = topPos + THROTTLE_Y + 4;
        int color = temperatureK >= MagmaCoreThermalLogic.RAZOR_HEAT_THRESHOLD_K
                ? 0xFFFF6B5E : 0xFFFFB347;
        guiGraphics.text(font, label, x, y, color, true);
    }

    private static String throttlePercentText(MagmaCoreThermalLogic.CoolantThrottle throttle) {
        return switch (throttle) {
            case SAFE -> "100%";
            case OVERCLOCK -> "60%";
            case RAZOR -> "35%";
            case OFF -> "0%";
        };
    }

    private static int throttleColor(MagmaCoreThermalLogic.CoolantThrottle throttle) {
        return switch (throttle) {
            case SAFE -> LABEL_COLOR;
            case OVERCLOCK -> 0xFFFFB347;
            case RAZOR -> 0xFFFF6B5E;
            case OFF -> 0xFF9FB4CC;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        int x = leftPos + THROTTLE_X;
        int y = topPos + THROTTLE_Y;
        if (button == 0 && mouseX >= x && mouseX < x + THROTTLE_W
                && mouseY >= y && mouseY < y + THROTTLE_H) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.getSoundManager().play(
                        MoltaSounds.valveTurn(1.20F, 0.55F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MagmaCoreMenu.BUTTON_THROTTLE);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Labelled bar tooltip: name plus value, no explanatory text. */
    private static Component barLabel(int barIndex, int amount, int capacity, int scramCooldown) {
        Component label = switch (barIndex) {
            case 0 -> fluidTooltip(null, "water", amount, capacity);
            case 1 -> fluidTooltip(null, "fuel", amount, capacity);
            case 2 -> fluidTooltip(null, "coolant", amount, capacity);
            case 3 -> fluidTooltip(null, "superheated_steam", amount, capacity);
            default -> Component.translatable("tooltip.molta.core_temperature",
                    String.format(Locale.ROOT, "%,d", amount));
        };
        if (barIndex == TEMP_BAR && scramCooldown > 0) {
            return label.copy().append(" / ").append(Component.translatable("tooltip.molta.scram"));
        }
        return label;
    }

    private void drawForgeProgress(GuiGraphicsExtractor guiGraphics, IntSplitContainerData data) {
        int progress = data.value(6);
        int duration = Math.max(1, data.value(7));
        if (progress <= 0) {
            return;
        }
        int height = Math.max(1, Math.min(ARROW_H, Math.round(ARROW_H * (progress / (float) duration))));
        guiGraphics.blit(MoltaGuiPipelines.guiTextured(), TEXTURE_CORE, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                ARROW_W, height, 256, 256);
    }
}
