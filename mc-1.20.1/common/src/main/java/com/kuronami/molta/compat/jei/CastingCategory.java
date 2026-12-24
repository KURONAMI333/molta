package com.kuronami.molta.compat.jei;

import com.kuronami.molta.recipe.CastingRecipe;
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
import net.minecraft.world.item.crafting.Ingredient;

public class CastingCategory extends AbstractRecipeCategory<CastingRecipe> {
    private final MoltaJeiCard card;

    public CastingCategory(RecipeType<CastingRecipe> recipeType, Component title,
            IDrawable icon, MoltaJeiCard card) {
        super(recipeType, title, icon, MoltaJeiCard.WIDTH, MoltaJeiCard.HEIGHT);
        this.card = card;
    }


    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CastingRecipe recipe,
            IFocusGroup focuses) {
        long amount = MoltaJeiCard.toJeiFluidAmount(recipe.getAmount());
        var fluidSlot = card.tankFrame(builder.addInputSlot(14, 6))
                .setFluidRenderer(MoltaJeiCard.tankCapacity(recipe.getAmount()), true, 16, 40);
        FluidTagResolver.resolve(recipe.getFluid()).forEach(
                fluid -> fluidSlot.addFluidStack(fluid, amount));
        card.itemFrame(builder.addInputSlot(44, 17)).addIngredients(recipe.getCast());
        var outputSlot = card.itemFrame(builder.addOutputSlot(112, 17));
        var level = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        var resolved = recipe.resolveResult(level);
        if (!resolved.isEmpty()) {
            outputSlot.addItemStack(resolved);
        } else if (recipe.getResultTag().isPresent()) {
            outputSlot.addIngredients(Ingredient.of(recipe.getResultTag().get()));
        } else {
            outputSlot.addItemStack(recipe.getResult().copy());
        }
    }

    @Override
    public void draw(CastingRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        card.drawCard(guiGraphics);
        card.drawArrow(guiGraphics, 74, 17);
        card.drawFooter(guiGraphics, 16, false, recipe.getTicks(), true);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltipBuilder, CastingRecipe recipe,
            IRecipeSlotsView slotsView, double mouseX, double mouseY) {
        card.addProfileTooltip(tooltipBuilder, true, false, mouseX, mouseY);
        if (recipe.isConsumeCast()
                && mouseX >= 44 && mouseX < 62 && mouseY >= 17 && mouseY < 35) {
            tooltipBuilder.add(Component.translatable("jei.molta.casting.consumes_input"));
        }
    }
}
