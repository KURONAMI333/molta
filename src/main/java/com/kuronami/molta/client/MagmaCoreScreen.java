package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.MagmaCoreBlockEntity;
import com.kuronami.molta.registry.menu.IntSplitContainerData;
import com.kuronami.molta.registry.menu.MagmaCoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Magma Core screen: five vertical bars from {@code magma_core_gui.png}
 * (x = 14/28/42/126/144, y = 17, height 50) showing water, geothermal fuel,
 * coolant, superheated steam output and core temperature. Every bar has a
 * labelled hover tooltip; the temperature bar blinks while the core is
 * scrammed. Labels and values only, no explanatory text.
 */
public class MagmaCoreScreen extends AbstractSteamMachineScreen<MagmaCoreMenu> {
    private static final ResourceLocation TEXTURE_CORE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/magma_core_gui.png");

    private static final int BAR_Y = 17;
    private static final int[] BAR_X = {14, 28, 42, 126, 144};
    private static final int U_GOLD = 176;
    private static final int U_BLUE = 188;
    private static final int U_ORANGE = 200;
    private static final int U_CYAN = 212;
    private static final int[] BAR_U = {U_BLUE, U_GOLD, U_CYAN, U_ORANGE, U_GOLD};
    private static final int TEMP_BAR = 4;

    public MagmaCoreScreen(MagmaCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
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
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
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
                guiGraphics.renderTooltip(font, barLabel(i, amounts[i], barCapacity(i), data.value(8)),
                        mouseX, mouseY);
                break;
            }
        }
    }

    /** Labelled bar tooltip: name plus value, no explanatory text. */
    private static Component barLabel(int barIndex, int amount, int capacity, int scramCooldown) {
        if (barIndex == TEMP_BAR) {
            Component label = Component.translatable("tooltip.molta.core_temperature",
                    String.format(Locale.ROOT, "%,d", amount));
            if (scramCooldown > 0) {
                return label.copy().append(" / ")
                        .append(Component.translatable("tooltip.molta.scram"));
            }
            return label;
        }
        String value = String.format(Locale.ROOT, "%,d", amount);
        String max = String.format(Locale.ROOT, "%,d mB", capacity);
        return switch (barIndex) {
            case 0 -> Component.translatable("tooltip.molta.water", value, max);
            case 1 -> Component.translatable("tooltip.molta.fuel", value, max);
            case 2 -> Component.translatable("tooltip.molta.coolant", value, max);
            default -> Component.translatable("tooltip.molta.superheated_steam", value, max);
        };
    }

    private void drawForgeProgress(GuiGraphics guiGraphics, IntSplitContainerData data) {
        int progress = data.value(6);
        int duration = Math.max(1, data.value(7));
        if (progress <= 0) {
            return;
        }
        int width = Math.max(1, Math.min(18, Math.round(18 * (progress / (float) duration))));
        // Solid sprite strip (top rows of the gold column) under the output slot.
        guiGraphics.blit(TEXTURE_CORE, leftPos + 89, topPos + 68, U_GOLD, 0, width, 2, 256, 256);
    }
}
