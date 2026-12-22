package com.kuronami.molta.compat.emi;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModBlocks;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;

/** EMI categories for every Molta recipe type, keyed {@code emi.category.molta.<type>}. */
public final class MoltaCategories {
    public static final EmiRecipeCategory CRUSHING = category("crushing", ModBlocks.STEAM_CRUSHER.get());
    public static final EmiRecipeCategory STEAM_SMELTING = category("steam_smelting", ModBlocks.STEAM_FURNACE.get());
    public static final EmiRecipeCategory ROLLING = category("rolling", ModBlocks.STEAM_ROLLER.get());
    public static final EmiRecipeCategory MELTING = category("melting", ModBlocks.CRUCIBLE_MELTER.get());
    public static final EmiRecipeCategory ALLOYING = category("alloying", ModBlocks.ALLOY_MIXER.get());
    public static final EmiRecipeCategory CASTING = category("casting", ModBlocks.CASTING_STAMPER.get());
    public static final EmiRecipeCategory WASHING = category("washing", ModBlocks.ORE_WASHER.get());
    public static final EmiRecipeCategory SAWING = category("sawing", ModBlocks.STEAM_SAW.get());
    public static final EmiRecipeCategory DISTILLING = category("distilling", ModBlocks.DISTILLATION_ALEMBIC.get());
    public static final EmiRecipeCategory QUENCHING = category("quenching", ModBlocks.QUENCHING_BATH.get());
    public static final EmiRecipeCategory CORE_FORGING = category("core_forging", ModBlocks.MAGMA_CORE_CONTROLLER.get());

    private MoltaCategories() {
    }

    private static EmiRecipeCategory category(String path, net.minecraft.world.level.block.Block workstation) {
        return new EmiRecipeCategory(
                ResourceLocation.fromNamespaceAndPath(Molta.MODID, path),
                EmiStack.of(workstation));
    }
}
