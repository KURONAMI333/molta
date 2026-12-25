package com.kuronami.molta.compat.jei;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.RecipeCardLayout;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.platform.MoltaClientPlatform;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Locale;

/**
 * Shared steampunk card (152x68) from {@code textures/gui/jei_molta.png}:
 * brass background, slot/tank frames, animated arrow and numeric footer.
 * Footer text is drawn dark on the light card interior, never white.
 */
public final class MoltaJeiCard {
    public static final int WIDTH = RecipeCardLayout.WIDTH;
    public static final int HEIGHT = RecipeCardLayout.HEIGHT;
    static final int TEXT_COLOR = 0xFF3A3630;

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/jei_molta.png");

    private final IDrawableStatic background;
    private final IDrawableStatic slotFrame;
    private final IDrawableStatic tankFrame;
    private final IDrawableStatic tankOverlay;
    private final IDrawableStatic arrowEmpty;
    private final IDrawableAnimated arrowAnimated;
    private final IDrawableStatic badgeSteamNormal;
    private final IDrawableStatic badgeSteamSuperheated;
    private final IDrawableStatic badgeClock;
    private final IDrawableStatic badgeHeavy;
    private final IDrawableStatic badgePrecision;
    private final IDrawableStatic plus;

    public MoltaJeiCard(IGuiHelper guiHelper) {
        this.background = guiHelper.createDrawable(TEXTURE, 0, 0, WIDTH, HEIGHT);
        this.slotFrame = guiHelper.createDrawable(TEXTURE, 156, 0, 18, 18);
        this.tankFrame = guiHelper.createDrawable(TEXTURE, 184, 0, 18, 42);
        this.tankOverlay = guiHelper.createDrawable(TEXTURE, 205, 1, 16, 40);
        this.arrowEmpty = guiHelper.createDrawable(TEXTURE, 156, 22, 24, 16);
        this.arrowAnimated = guiHelper.drawableBuilder(TEXTURE, 156, 40, 24, 16)
                .setTextureSize(256, 256)
                .buildAnimated(60, IDrawableAnimated.StartDirection.LEFT, false);
        this.badgeSteamNormal = guiHelper.createDrawable(TEXTURE, 0, 72, 10, 10);
        this.badgeSteamSuperheated = guiHelper.createDrawable(TEXTURE, 12, 72, 10, 10);
        this.badgeClock = guiHelper.createDrawable(TEXTURE, 24, 72, 10, 10);
        this.badgeHeavy = guiHelper.createDrawable(TEXTURE, 36, 72, 10, 10);
        this.badgePrecision = guiHelper.createDrawable(TEXTURE, 48, 72, 10, 10);
        this.plus = guiHelper.getRecipePlusSign();
    }

    public IDrawableStatic background() {
        return background;
    }

    /** Draws the card background; categories call this first in {@code draw()}. */
    public void drawCard(GuiGraphics guiGraphics) {
        background.draw(guiGraphics, 0, 0);
    }

    /** Frames a 16x16 item slot with the 18x18 brass frame at (x-1, y-1). */
    public IRecipeSlotBuilder itemFrame(IRecipeSlotBuilder slot) {
        slot.setBackground(slotFrame, -1, -1);
        return slot;
    }

    /** Frames a 16x40 fluid slot with the 18x42 brass tank and glass overlay. */
    public IRecipeSlotBuilder tankFrame(IRecipeSlotBuilder slot) {
        slot.setBackground(tankFrame, -1, -1);
        slot.setOverlay(tankOverlay, 0, 0);
        return slot;
    }

    /** Adds an ingredient, folding a required count > 1 into the shown stack count. */
    public static void addIngredient(IRecipeSlotBuilder slot, Ingredient ingredient, int count) {
        if (count <= 1) {
            slot.addIngredients(ingredient);
            return;
        }
        for (ItemStack item : ingredient.getItems()) {
            ItemStack copy = item.copy();
            copy.setCount(count);
            slot.addItemStack(copy);
        }
    }

    public void drawArrow(GuiGraphics guiGraphics, int x, int y) {
        arrowEmpty.draw(guiGraphics, x, y);
        arrowAnimated.draw(guiGraphics, x, y);
    }

    public void drawPlus(GuiGraphics guiGraphics, int x, int y) {
        plus.draw(guiGraphics, x, y);
    }

    /** Numeric footer: steam draw left, time center, profile badge right. */
    public void drawFooter(GuiGraphics guiGraphics, int steamMbPerTick, boolean superheated,
            int ticks, boolean precision) {
        var font = Minecraft.getInstance().font;
        (superheated ? badgeSteamSuperheated : badgeSteamNormal).draw(guiGraphics, RecipeCardLayout.STEAM_ICON_X, RecipeCardLayout.FOOTER_ICON_Y);
        guiGraphics.drawString(font, steamMbPerTick + " mB/t", RecipeCardLayout.STEAM_TEXT_X, RecipeCardLayout.FOOTER_TEXT_Y, TEXT_COLOR, false);
        badgeClock.draw(guiGraphics, RecipeCardLayout.CLOCK_X, RecipeCardLayout.FOOTER_ICON_Y);
        guiGraphics.drawString(font, formatSeconds(ticks), RecipeCardLayout.SECONDS_X, RecipeCardLayout.FOOTER_TEXT_Y, TEXT_COLOR, false);
        (precision ? badgePrecision : badgeHeavy).draw(guiGraphics, 136, RecipeCardLayout.FOOTER_ICON_Y);
    }

    /** Core-forging footer: superheated steam, time, and the minimum core temperature. */
    public void drawForgeFooter(GuiGraphics guiGraphics, int steamMbPerTick, int ticks, int minTempK) {
        var font = Minecraft.getInstance().font;
        badgeSteamSuperheated.draw(guiGraphics, RecipeCardLayout.STEAM_ICON_X, RecipeCardLayout.FOOTER_ICON_Y);
        guiGraphics.drawString(font, steamMbPerTick + " mB/t", RecipeCardLayout.STEAM_TEXT_X, RecipeCardLayout.FOOTER_TEXT_Y, TEXT_COLOR, false);
        badgeClock.draw(guiGraphics, RecipeCardLayout.CLOCK_X, RecipeCardLayout.FOOTER_ICON_Y);
        guiGraphics.drawString(font, formatSeconds(ticks), RecipeCardLayout.SECONDS_X, RecipeCardLayout.FOOTER_TEXT_Y, TEXT_COLOR, false);
        String tempText = minTempK + " K";
        guiGraphics.drawString(font, tempText, RecipeCardLayout.rightAlignedX(font.width(tempText)),
                RecipeCardLayout.FOOTER_TEXT_Y, TEXT_COLOR, false);
    }

    /** Pressure window row above the footer, right-aligned; hidden when the recipe has none. */
    public void drawPressureRequirement(GuiGraphics guiGraphics, float minBar, float maxBar) {
        if (!SteamPressureLogic.hasPressureRequirement(minBar, maxBar)) {
            return;
        }
        String label = SteamPressureLogic.formatPressureRequirement(minBar, maxBar);
        var font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, label, RecipeCardLayout.rightAlignedX(font.width(label)),
                RecipeCardLayout.PRESSURE_TEXT_Y, TEXT_COLOR, false);
    }

    /** Pure-number tooltip: the profile band range, only over the profile badge. */
    public void addProfileTooltip(ITooltipBuilder tooltipBuilder, boolean precision,
            boolean superheated, double mouseX, double mouseY) {
        if (mouseX >= 136 && mouseX < 146 && mouseY >= 54 && mouseY < 64) {
            tooltipBuilder.add(Component.literal(profileRange(precision, superheated)));
        }
    }

    static String profileRange(boolean precision, boolean superheated) {
        return SteamPressureLogic.rangeLabel(
                precision ? SteamPressureLogic.Profile.PRECISION : SteamPressureLogic.Profile.HEAVY,
                superheated);
    }

    static String formatSeconds(int ticks) {
        return ticks % 20 == 0 ? (ticks / 20) + "s"
                : String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }

    static void text(GuiGraphics guiGraphics, String value, int x, int y) {
        guiGraphics.drawString(Minecraft.getInstance().font, value, x, y, TEXT_COLOR, false);
    }

    static String chanceText(float chance) {
        return Math.round(chance * 100.0F) + "%";
    }

    static long tankCapacity(long amount) {
        long base = Math.max(1000L, amount);
        long converted = toJeiFluidAmount(base);
        return Math.max(1000L, converted);
    }

    /** Converts millibuckets to the JEI platform fluid unit (droplets on Fabric, mB on NeoForge). */
    static long toJeiFluidAmount(long mb) {
        try {
            return MoltaClientPlatform.get().toJeiFluidAmount(mb);
        } catch (RuntimeException | LinkageError e) {
            return mb;
        }
    }
}
