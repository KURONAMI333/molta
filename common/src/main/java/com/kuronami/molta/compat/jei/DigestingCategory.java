package com.kuronami.molta.compat.jei;

import com.kuronami.molta.compat.RecipeCardLayout;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.registry.blockentity.SteamDigesterBlockEntity;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * JEI category for {@code molta:digesting}: shows primary/secondary item
 * inputs, optional tagged input fluid, output fluid + primary/chance secondary
 * items, blowdown steam drain, and the required BAR pressure window.
 */
public class DigestingCategory extends AbstractRecipeCategory<RecipeHolder<DigestingRecipe>> {
    private static final int ARROW_X = 55;
    private static final int ARROW_Y = 17;
    private static final int CLOCK_X = 58;
    private static final int SECONDS_X = 70;

    private final MoltaJeiCard card;

    public DigestingCategory(RecipeType<RecipeHolder<DigestingRecipe>> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<DigestingRecipe> recipeHolder,
            IFocusGroup focuses) {
        DigestingRecipe recipe = recipeHolder.value();
        MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(8, 7)),
                recipe.getInput(), recipe.getInputCount());
        if (recipe.getSecondaryInputCount() > 0 && recipe.getSecondaryInput().isPresent()) {
            MoltaJeiCard.addIngredient(card.itemFrame(builder.addInputSlot(8, 28)),
                    recipe.getSecondaryInput().get(), recipe.getSecondaryInputCount());
        }
        if (recipe.getInputFluidMb() > 0 && recipe.getInputFluidTag().isPresent()) {
            List<Fluid> fluids = resolveTagSafely(recipe.getInputFluidTag().get());
            if (!fluids.isEmpty()) {
                long amount = MoltaJeiCard.toJeiFluidAmount(recipe.getInputFluidMb());
                var slot = card.tankFrame(builder.addInputSlot(30, 6))
                        .setFluidRenderer(MoltaJeiCard.tankCapacity(recipe.getInputFluidMb()), true, 16, 40);
                for (Fluid fluid : fluids) {
                    slot.addFluidStack(fluid, amount);
                }
            }
        }
        var outputFluid = recipe.getOutputFluid();
        if (!outputFluid.isEmpty()) {
            long outputAmount = MoltaJeiCard.toJeiFluidAmount(outputFluid.getAmount());
            card.tankFrame(builder.addOutputSlot(88, 6))
                    .setFluidRenderer(MoltaJeiCard.tankCapacity(outputFluid.getAmount()), true, 16, 40)
                    .addFluidStack(outputFluid.getFluid(), outputAmount);
        }
        ItemStack primaryOut = recipe.resolveOutput();
        if (!primaryOut.isEmpty()) {
            card.itemFrame(builder.addOutputSlot(110, 7)).addItemStack(primaryOut);
        }
        ItemStack secondaryOut = recipe.resolveSecondary();
        if (!secondaryOut.isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            card.itemFrame(builder.addOutputSlot(110, 28)).addItemStack(secondaryOut);
        }
    }

    private static List<Fluid> resolveTagSafely(net.minecraft.tags.TagKey<Fluid> tag) {
        try {
            return FluidTagResolver.resolve(tag);
        } catch (IllegalStateException ignored) {
            return List.of();
        }
    }

    @Override
    public void draw(RecipeHolder<DigestingRecipe> recipeHolder, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        DigestingRecipe recipe = recipeHolder.value();
        card.drawArrow(guiGraphics, 55, 17);

        var font = Minecraft.getInstance().font;
        if (recipe.getBlowdownMb() > 0) {
            String bd = "-" + recipe.getBlowdownMb() + "mB";
            int bx = (ARROW_X + 12) - font.width(bd) / 2;
            guiGraphics.drawString(font, bd, bx, 37, MoltaJeiCard.TEXT_COLOR, false);
        }
        if (!recipe.getOutputFluid().isEmpty()) {
            MoltaJeiCard.text(guiGraphics, String.valueOf(recipe.getOutputFluid().getAmount()), 130, 11);
        }
        ItemStack secondaryOut = recipe.resolveSecondary();
        if (!secondaryOut.isEmpty() && recipe.getSecondaryChance() > 0.0F) {
            MoltaJeiCard.text(guiGraphics, MoltaJeiCard.chanceText(recipe.getSecondaryChance()), 130, 32);
        }

        // Custom footer: steam/t left, time center, required BAR window right-aligned.
        guiGraphics.drawString(font, SteamDigesterBlockEntity.BASE_STEAM_PER_TICK + " mB/t",
                RecipeCardLayout.STEAM_TEXT_X, RecipeCardLayout.FOOTER_TEXT_Y, MoltaJeiCard.TEXT_COLOR, false);
        guiGraphics.drawString(font, MoltaJeiCard.formatSeconds(recipe.getTicks()),
                SECONDS_X, RecipeCardLayout.FOOTER_TEXT_Y, MoltaJeiCard.TEXT_COLOR, false);
        // Reuse MoltaJeiCard icons for steam & clock via blit.
        var cardTex = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                com.kuronami.molta.Molta.MODID, "textures/gui/jei_molta.png");
        guiGraphics.blit(cardTex, RecipeCardLayout.STEAM_ICON_X, RecipeCardLayout.FOOTER_ICON_Y,
                0, 72, 10, 10, 256, 256);
        guiGraphics.blit(cardTex, CLOCK_X, RecipeCardLayout.FOOTER_ICON_Y,
                24, 72, 10, 10, 256, 256);

        String barText = SteamPressureLogic.formatPressureRequirement(recipe.getMinBar(), recipe.getMaxBar());
        if (!barText.isEmpty()) {
            int barX = RecipeCardLayout.rightAlignedX(font.width(barText));
            guiGraphics.drawString(font, barText, barX, RecipeCardLayout.FOOTER_TEXT_Y,
                    MoltaJeiCard.TEXT_COLOR, false);
        } else {
            guiGraphics.blit(cardTex, 136, RecipeCardLayout.FOOTER_ICON_Y,
                    48, 72, 10, 10, 256, 256);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, RecipeHolder<DigestingRecipe> recipeHolder,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        DigestingRecipe recipe = recipeHolder.value();
        if (recipe.getBlowdownMb() > 0 && mouseX >= 48 && mouseX < 86 && mouseY >= 35 && mouseY < 47) {
            tooltipBuilder.add(Component.literal("-" + recipe.getBlowdownMb() + " mB"));
            return;
        }
        String barText = SteamPressureLogic.formatPressureRequirement(recipe.getMinBar(), recipe.getMaxBar());
        if (barText.isEmpty()) {
            card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
        } else if (mouseX >= 92 && mouseX < 148 && mouseY >= 52 && mouseY < 65) {
            tooltipBuilder.add(Component.literal(barText));
        }
    }
}
