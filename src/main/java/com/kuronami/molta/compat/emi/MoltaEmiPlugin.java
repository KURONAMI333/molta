package com.kuronami.molta.compat.emi;

import com.kuronami.molta.compat.emi.recipes.AlloyingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CastingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CoreForgingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CrushingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.DistillingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.MeltingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.QuenchingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.RollingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.SawingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.SteamSmeltingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.WashingEmiRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModRecipeTypes;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;

/**
 * EMI entrypoint. Only ever loaded by EMI itself when EMI is present; no
 * common code references this class, so its absence is a no-op.
 */
@EmiEntrypoint
public class MoltaEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(MoltaCategories.CRUSHING);
        registry.addCategory(MoltaCategories.STEAM_SMELTING);
        registry.addCategory(MoltaCategories.ROLLING);
        registry.addCategory(MoltaCategories.MELTING);
        registry.addCategory(MoltaCategories.ALLOYING);
        registry.addCategory(MoltaCategories.CASTING);
        registry.addCategory(MoltaCategories.WASHING);
        registry.addCategory(MoltaCategories.SAWING);
        registry.addCategory(MoltaCategories.DISTILLING);
        registry.addCategory(MoltaCategories.QUENCHING);
        registry.addCategory(MoltaCategories.CORE_FORGING);

        registry.addWorkstation(MoltaCategories.CRUSHING, EmiStack.of(ModBlocks.STEAM_CRUSHER.get()));
        registry.addWorkstation(MoltaCategories.STEAM_SMELTING, EmiStack.of(ModBlocks.STEAM_FURNACE.get()));
        registry.addWorkstation(MoltaCategories.ROLLING, EmiStack.of(ModBlocks.STEAM_ROLLER.get()));
        registry.addWorkstation(MoltaCategories.MELTING, EmiStack.of(ModBlocks.CRUCIBLE_MELTER.get()));
        registry.addWorkstation(MoltaCategories.ALLOYING, EmiStack.of(ModBlocks.ALLOY_MIXER.get()));
        registry.addWorkstation(MoltaCategories.CASTING, EmiStack.of(ModBlocks.CASTING_STAMPER.get()));
        registry.addWorkstation(MoltaCategories.WASHING, EmiStack.of(ModBlocks.ORE_WASHER.get()));
        registry.addWorkstation(MoltaCategories.SAWING, EmiStack.of(ModBlocks.STEAM_SAW.get()));
        registry.addWorkstation(MoltaCategories.DISTILLING, EmiStack.of(ModBlocks.DISTILLATION_ALEMBIC.get()));
        registry.addWorkstation(MoltaCategories.QUENCHING, EmiStack.of(ModBlocks.QUENCHING_BATH.get()));
        registry.addWorkstation(MoltaCategories.CORE_FORGING, EmiStack.of(ModBlocks.MAGMA_CORE_CONTROLLER.get()));
        registry.addWorkstation(MoltaCategories.CORE_FORGING, EmiStack.of(ModBlocks.MAGMA_CORE_FORGE_PORT.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.SMELTING, EmiStack.of(ModBlocks.STEAM_FURNACE.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, EmiStack.of(ModBlocks.STEAM_ASSEMBLER.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.STONECUTTING, EmiStack.of(ModBlocks.STEAM_SAW.get()));

        var recipeManager = registry.getRecipeManager();
        recipeManager.getAllRecipesFor(ModRecipeTypes.CRUSHING.get())
                .forEach(holder -> registry.addRecipe(new CrushingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get())
                .forEach(holder -> registry.addRecipe(new SteamSmeltingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.ROLLING.get())
                .forEach(holder -> registry.addRecipe(new RollingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.MELTING.get())
                .forEach(holder -> registry.addRecipe(new MeltingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.ALLOYING.get())
                .forEach(holder -> registry.addRecipe(new AlloyingEmiRecipe(holder)));
        var emiLevel = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        recipeManager.getAllRecipesFor(ModRecipeTypes.CASTING.get()).stream()
                .filter(holder -> emiLevel == null || !holder.value().resolveResult(emiLevel).isEmpty())
                .forEach(holder -> registry.addRecipe(new CastingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.WASHING.get())
                .forEach(holder -> registry.addRecipe(new WashingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.SAWING.get())
                .forEach(holder -> registry.addRecipe(new SawingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.DISTILLING.get())
                .forEach(holder -> registry.addRecipe(new DistillingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.QUENCHING.get())
                .forEach(holder -> registry.addRecipe(new QuenchingEmiRecipe(holder)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())
                .forEach(holder -> registry.addRecipe(new CoreForgingEmiRecipe(holder)));
    }
}
