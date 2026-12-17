package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * Magma Core screen: five vertical bars from {@code magma_core_gui.png}
 * (x = 14/30/46/136/154, y = 20, height 50) showing water, geothermal fuel,
 * coolant, superheated steam output and core temperature. Every bar has a
 * labelled hover tooltip; the temperature bar blinks while the core is
 * scrammed. Labels and values only, no explanatory text.
 */
public class MagmaCoreScreen extends AbstractSteamMachineScreen<MagmaCoreMenu> {
    private static final ResourceLocation TEXTURE_CORE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/magma_core_gui.png");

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

    public MagmaCoreScreen(MagmaCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageHeight = 197;
        this.inventoryLabelY = 106;
    }

    @Override
    protected ResourceLocation guiTexture() {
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
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(guiTexture(), leftPos, topPos, 0, 0, imageWidth, CHAMBER_H, 256, 256);
        guiGraphics.blit(VANILLA_INVENTORY, leftPos, topPos + CHAMBER_H, 0, 131, imageWidth, 91, 256, 256);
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

    private void drawForgeProgress(GuiGraphics guiGraphics, IntSplitContainerData data) {
        int progress = data.value(6);
        int duration = Math.max(1, data.value(7));
        if (progress <= 0) {
            return;
        }
        int height = Math.max(1, Math.min(ARROW_H, Math.round(ARROW_H * (progress / (float) duration))));
        guiGraphics.blit(TEXTURE_CORE, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_U, ARROW_V,
                ARROW_W, height, 256, 256);
    }
}
