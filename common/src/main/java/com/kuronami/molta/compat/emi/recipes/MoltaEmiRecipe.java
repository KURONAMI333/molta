package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.RecipeCardLayout;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.compat.emi.EmiFluidTagResolver;
import com.kuronami.molta.platform.MoltaClientPlatform;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import com.kuronami.molta.transfer.MoltaFluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared helpers for Molta's EMI recipes. Layouts mirror the JEI categories:
 * the same 152x68 steampunk card from {@code textures/gui/jei_molta.png}.
 * This whole package is EMI-only and must stay unreferenced from common code.
 */
public abstract class MoltaEmiRecipe extends BasicEmiRecipe {
    protected static final int CARD_W = RecipeCardLayout.WIDTH;
    protected static final int CARD_H = RecipeCardLayout.HEIGHT;
    protected static final int TEXT_COLOR = 0xFF3A3630;

    protected static final ResourceLocation CARD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/gui/jei_molta.png");

    protected MoltaEmiRecipe(EmiRecipeCategory category, ResourceLocation id, int width, int height) {
        super(category, id, width, height);
    }

    protected static ResourceLocation emiId(String categoryPath, ResourceLocation recipeId) {
        return ResourceLocation.fromNamespaceAndPath(
                Molta.MODID, categoryPath + "/" + recipeId.getNamespace() + "/" + recipeId.getPath());
    }

    protected static EmiIngredient ing(Ingredient ingredient) {
        return EmiIngredient.of(ingredient);
    }

    protected static EmiIngredient ing(Ingredient ingredient, long count) {
        return EmiIngredient.of(ingredient, count);
    }

    protected static EmiStack stack(ItemStack itemStack) {
        return EmiStack.of(itemStack.copy());
    }

    protected static EmiStack chanceStack(ItemStack itemStack, float chance) {
        EmiStack stack = EmiStack.of(itemStack.copy());
        return chance > 0.0F ? stack.setChance(chance) : stack;
    }

    protected static EmiStack fluid(MoltaFluidStack fluidStack) {
        return EmiStack.of(fluidStack.getFluid(), emiAmount(fluidStack.getAmount()));
    }

    /** Fluid tag input resolved to concrete fluids (one per fluid type). */
    protected static EmiIngredient fluidTag(TagKey<Fluid> tag, long amount) {
        long converted = emiAmount(amount);
        List<Fluid> fluids = EmiFluidTagResolver.resolve(tag);
        if (fluids.isEmpty()) {
            return EmiIngredient.of(tag, converted);
        }
        List<EmiIngredient> stacks = new ArrayList<>(fluids.size());
        for (Fluid fluid : fluids) {
            stacks.add(EmiStack.of(fluid, converted));
        }
        return stacks.size() == 1 ? stacks.get(0) : EmiIngredient.of(stacks, converted);
    }

    /** Converts millibuckets to EMI fluid units (NeoForge mB, Fabric droplets). */
    protected static long emiAmount(long millibuckets) {
        try {
            long clamped = Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, millibuckets));
            return MoltaClientPlatform.get().toEmiFluidAmount((int) clamped);
        } catch (RuntimeException | LinkageError e) {
            return millibuckets;
        }
    }

    /** Draws the 152x68 card background. Call first so widgets stack above it. */
    protected void cardBackground(WidgetHolder widgets) {
        widgets.addTexture(CARD_TEXTURE, 0, 0, CARD_W, CARD_H, 0, 0);
    }

    /** Adds a 16x16 item slot framed by the 18x18 brass frame at (x-1, y-1). */
    protected SlotWidget slot(WidgetHolder widgets, EmiIngredient ingredient, int x, int y) {
        return widgets.addSlot(ingredient, x - 1, y - 1)
                .customBackground(CARD_TEXTURE, 156, 0, 18, 18)
                .recipeContext(this);
    }

    /**
     * Adds a 16x40 fluid tank inside the 18x42 brass tank frame at (x-1, y-1),
     * with the glass/tick overlay above the fluid. TankWidget.backgroundTexture
     * is not used: it passes its own (null) texture field instead of the argument.
     */
    protected SlotWidget tank(WidgetHolder widgets, EmiIngredient ingredient, int x, int y, int amount) {
        widgets.addTexture(CARD_TEXTURE, x - 1, y - 1, 18, 42, 184, 0);
        SlotWidget tank = widgets.addTank(ingredient, x - 1, y - 1, 18, 42, capacity(amount))
                .drawBack(false)
                .recipeContext(this);
        widgets.addTexture(CARD_TEXTURE, x, y, 16, 40, 205, 1);
        return tank;
    }

    /** Animated arrow: unlit sprite with the lit sprite filling left to right. */
    protected void arrow(WidgetHolder widgets, int x, int y) {
        widgets.addTexture(CARD_TEXTURE, x, y, 24, 16, 156, 22);
        widgets.addAnimatedTexture(CARD_TEXTURE, x, y, 24, 16, 156, 40, 3000, true, false, false);
    }

    /** Numeric footer: steam draw left, time center, profile badge right (hover shows the band range). */
    protected void footer(WidgetHolder widgets, int steamMbPerTick, boolean superheated,
            int ticks, boolean precision) {
        widgets.addTexture(CARD_TEXTURE, RecipeCardLayout.STEAM_ICON_X, RecipeCardLayout.FOOTER_ICON_Y, 10, 10, superheated ? 12 : 0, 72);
        text(widgets, steamMbPerTick + " mB/t", RecipeCardLayout.STEAM_TEXT_X, RecipeCardLayout.FOOTER_TEXT_Y);
        widgets.addTexture(CARD_TEXTURE, RecipeCardLayout.CLOCK_X, RecipeCardLayout.FOOTER_ICON_Y, 10, 10, 24, 72);
        text(widgets, formatTicks(ticks), RecipeCardLayout.SECONDS_X, RecipeCardLayout.FOOTER_TEXT_Y);
        widgets.addTexture(CARD_TEXTURE, 136, RecipeCardLayout.FOOTER_ICON_Y, 10, 10, precision ? 48 : 36, 72);
        widgets.addTooltipText(List.of(Component.literal(profileRange(precision, superheated))),
                136, RecipeCardLayout.FOOTER_ICON_Y, 10, 10);
    }

    /** Pressure window row above the footer, right-aligned; hidden when the recipe has none. */
    protected void pressureRequirement(WidgetHolder widgets, float minBar, float maxBar) {
        if (!SteamPressureLogic.hasPressureRequirement(minBar, maxBar)) {
            return;
        }
        String label = SteamPressureLogic.formatPressureRequirement(minBar, maxBar);
        int width = Minecraft.getInstance().font.width(label);
        text(widgets, label, RecipeCardLayout.rightAlignedX(width), RecipeCardLayout.PRESSURE_TEXT_Y);
    }

    protected static void text(WidgetHolder widgets, String value, int x, int y) {
        widgets.addText(Component.literal(value), x, y, TEXT_COLOR, false);
    }

    protected static String chanceText(float chance) {
        return Math.round(chance * 100.0F) + "%";
    }

    protected static String profileRange(boolean precision, boolean superheated) {
        return SteamPressureLogic.rangeLabel(
                precision ? SteamPressureLogic.Profile.PRECISION : SteamPressureLogic.Profile.HEAVY,
                superheated);
    }

    protected static String formatTicks(int ticks) {
        return ticks % 20 == 0 ? (ticks / 20) + "s"
                : String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }

    protected static int capacity(int amount) {
        long converted = emiAmount(Math.max(1000, amount));
        return (int) Math.max(1000L, Math.min(Integer.MAX_VALUE, converted));
    }
}
