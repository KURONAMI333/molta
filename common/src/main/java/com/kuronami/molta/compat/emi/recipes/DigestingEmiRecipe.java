package com.kuronami.molta.compat.emi.recipes;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.RecipeCardLayout;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

/**
 * EMI recipe card for {@code molta:digesting}, mirroring {@code DigestingCategory}.
 */
public class DigestingEmiRecipe extends MoltaEmiRecipe {
    public static final EmiRecipeCategory CATEGORY = new EmiRecipeCategory(
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "digesting"),
            EmiStack.of(ModBlocks.STEAM_DIGESTER.get()));

    private static final int ARROW_X = 55;
    private static final int ARROW_Y = 17;
    private static final int CLOCK_X = 58;
    private static final int SECONDS_X = 70;

    private final DigestingRecipe recipe;

    public DigestingEmiRecipe(RecipeHolder<DigestingRecipe> holder) {
        super(CATEGORY, emiId("digesting", holder.id()), CARD_W, CARD_H);
        this.recipe = holder.value();
        inputs.add(ing(recipe.getInput(), recipe.getInputCount()));
        if (recipe.getSecondaryInputCount() > 0 && recipe.getSecondaryInput().isPresent()) {
            inputs.add(ing(recipe.getSecondaryInput().get(), recipe.getSecondaryInputCount()));
        }
        if (recipe.getInputFluidMb() > 0 && recipe.getInputFluidTag().isPresent()) {
            inputs.add(fluidTag(recipe.getInputFluidTag().get(), recipe.getInputFluidMb()));
        }
        if (!recipe.getOutputFluid().isEmpty()) {
            outputs.add(fluid(recipe.getOutputFluid()));
        }
        ItemStack primaryOut = recipe.resolveOutput();
        if (!primaryOut.isEmpty()) {
            outputs.add(stack(primaryOut));
        }
        ItemStack secondaryOut = recipe.resolveSecondary();
        if (!secondaryOut.isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            outputs.add(chanceStack(secondaryOut, recipe.getSecondaryChance()));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        cardBackground(widgets);
        slot(widgets, ing(recipe.getInput(), recipe.getInputCount()), 8, 7);
        if (recipe.getSecondaryInputCount() > 0 && recipe.getSecondaryInput().isPresent()) {
            slot(widgets, ing(recipe.getSecondaryInput().get(), recipe.getSecondaryInputCount()), 8, 28);
        }
        if (recipe.getInputFluidMb() > 0 && recipe.getInputFluidTag().isPresent()) {
            tank(widgets, fluidTag(recipe.getInputFluidTag().get(), recipe.getInputFluidMb()),
                    30, 6, recipe.getInputFluidMb());
        }
        if (!recipe.getOutputFluid().isEmpty()) {
            int outAmount = recipe.getOutputFluid().getAmount();
            tank(widgets, fluid(recipe.getOutputFluid()), 88, 6, outAmount);
            text(widgets, String.valueOf(outAmount), 130, 11);
        }
        ItemStack primaryOut = recipe.resolveOutput();
        if (!primaryOut.isEmpty()) {
            slot(widgets, stack(primaryOut), 110, 7);
        }
        ItemStack secondaryOut = recipe.resolveSecondary();
        if (!secondaryOut.isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            slot(widgets, chanceStack(secondaryOut, recipe.getSecondaryChance()), 110, 28);
            text(widgets, chanceText(recipe.getSecondaryChance()), 130, 32);
        }
        arrow(widgets, 55, 17);

        var font = Minecraft.getInstance().font;
        if (recipe.getBlowdownMb() > 0) {
            String bd = "-" + recipe.getBlowdownMb() + "mB";
            int bx = (ARROW_X + 12) - font.width(bd) / 2;
            text(widgets, bd, bx, 37);
            widgets.addTooltipText(List.of(Component.literal("-" + recipe.getBlowdownMb() + " mB")),
                    48, 35, 38, 12);
        }

        widgets.addTexture(CARD_TEXTURE, RecipeCardLayout.STEAM_ICON_X, RecipeCardLayout.FOOTER_ICON_Y,
                10, 10, 0, 72);
        text(widgets, SteamDigesterBlockEntity.BASE_STEAM_PER_TICK + " mB/t",
                RecipeCardLayout.STEAM_TEXT_X, RecipeCardLayout.FOOTER_TEXT_Y);
        widgets.addTexture(CARD_TEXTURE, CLOCK_X, RecipeCardLayout.FOOTER_ICON_Y, 10, 10, 24, 72);
        text(widgets, formatTicks(recipe.getTicks()), SECONDS_X, RecipeCardLayout.FOOTER_TEXT_Y);

        String barText = SteamPressureLogic.formatPressureRequirement(recipe.getMinBar(), recipe.getMaxBar());
        if (!barText.isEmpty()) {
            int barX = RecipeCardLayout.rightAlignedX(font.width(barText));
            text(widgets, barText, barX, RecipeCardLayout.FOOTER_TEXT_Y);
            widgets.addTooltipText(List.of(Component.literal(barText)),
                    barX, RecipeCardLayout.FOOTER_ICON_Y, font.width(barText), 10);
        } else {
            widgets.addTexture(CARD_TEXTURE, 136, RecipeCardLayout.FOOTER_ICON_Y, 10, 10, 48, 72);
            widgets.addTooltipText(List.of(Component.literal(profileRange(true, false))),
                    136, RecipeCardLayout.FOOTER_ICON_Y, 10, 10);
        }
    }
}
