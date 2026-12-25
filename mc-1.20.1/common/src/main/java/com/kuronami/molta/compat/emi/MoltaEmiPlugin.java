package com.kuronami.molta.compat.emi;

import com.kuronami.molta.compat.emi.recipes.AlloyingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CastingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CoreForgingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.CrushingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.DigestingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.DistillingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.MeltingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.QuenchingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.RollingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.SawingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.SteamSmeltingEmiRecipe;
import com.kuronami.molta.compat.emi.recipes.WashingEmiRecipe;
import com.kuronami.molta.compat.CompatMetalVisibility;
import com.kuronami.molta.recipe.DynamicSawingResolver;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        registry.addCategory(DigestingEmiRecipe.CATEGORY);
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
        registry.addWorkstation(DigestingEmiRecipe.CATEGORY, EmiStack.of(ModBlocks.STEAM_DIGESTER.get()));
        registry.addWorkstation(MoltaCategories.QUENCHING, EmiStack.of(ModBlocks.QUENCHING_BATH.get()));
        registry.addWorkstation(MoltaCategories.CORE_FORGING, EmiStack.of(ModBlocks.MAGMA_CORE_CONTROLLER.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.SMELTING, EmiStack.of(ModBlocks.STEAM_FURNACE.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.STONECUTTING, EmiStack.of(ModBlocks.STEAM_SAW.get()));
        registry.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, EmiStack.of(ModBlocks.STEAM_CRAFTER.get()));
        registry.addRecipeHandler(ModMenus.STEAM_CRAFTER.get(), new StandardRecipeHandler<SteamCrafterMenu>() {
            @Override
            public List<Slot> getInputSources(SteamCrafterMenu handler) {
                List<Slot> slots = new ArrayList<>();
                for (int i = SteamCrafterMenu.CRAFT_SLOT_START; i < SteamCrafterMenu.CRAFT_SLOT_END; i++) {
                    slots.add(handler.getSlot(i));
                }
                for (int i = SteamCrafterMenu.PLAYER_START; i < handler.slots.size(); i++) {
                    slots.add(handler.getSlot(i));
                }
                return slots;
            }

            @Override
            public List<Slot> getCraftingSlots(SteamCrafterMenu handler) {
                List<Slot> slots = new ArrayList<>();
                for (int i = SteamCrafterMenu.CRAFT_SLOT_START; i < SteamCrafterMenu.CRAFT_SLOT_END; i++) {
                    slots.add(handler.getSlot(i));
                }
                return slots;
            }

            @Override
            @Nullable
            public Slot getOutputSlot(SteamCrafterMenu handler) {
                return handler.getSlot(SteamCrafterMenu.RESULT_SLOT);
            }

            @Override
            public boolean supportsRecipe(EmiRecipe recipe) {
                return recipe.getCategory() == VanillaEmiRecipeCategories.CRAFTING && recipe.supportsRecipeTree();
            }

            @Override
            public boolean canCraft(EmiRecipe recipe, EmiCraftContext<SteamCrafterMenu> context) {
                if (context.getScreenHandler().isPatternLocked()) {
                    return false;
                }
                return StandardRecipeHandler.super.canCraft(recipe, context);
            }
        });

        var recipeManager = registry.getRecipeManager();
        var emiLevel = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        RegistryAccess registryAccess = emiLevel == null ? null : emiLevel.registryAccess();
        if (registryAccess != null) {
            Set<Item> hiddenItems = new HashSet<>(CompatMetalVisibility.hiddenBucketItems());
            Set<Fluid> hiddenFluids = new HashSet<>(CompatMetalVisibility.hiddenFluids());
            registry.removeEmiStacks(stack -> {
                Object key = stack.getKey();
                return (key instanceof Item item && hiddenItems.contains(item))
                        || (key instanceof Fluid fluid && hiddenFluids.contains(fluid));
            });
        }
        recipeManager.getAllRecipesFor(ModRecipeTypes.CRUSHING.get()).stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .forEach(recipe -> registry.addRecipe(new CrushingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get())
                .forEach(recipe -> registry.addRecipe(new SteamSmeltingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.ROLLING.get()).stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .forEach(recipe -> registry.addRecipe(new RollingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.MELTING.get()).stream()
                .filter(recipe -> registryAccess == null
                        || CompatMetalVisibility.isMeltingVisible(recipe))
                .forEach(recipe -> registry.addRecipe(new MeltingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.ALLOYING.get()).stream()
                .filter(recipe -> registryAccess == null
                        || CompatMetalVisibility.isAlloyingVisible(recipe))
                .forEach(recipe -> registry.addRecipe(new AlloyingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.CASTING.get()).stream()
                .filter(recipe -> emiLevel == null || !recipe.resolveResult(emiLevel).isEmpty())
                .forEach(recipe -> registry.addRecipe(new CastingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.WASHING.get()).stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .forEach(recipe -> registry.addRecipe(new WashingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.SAWING.get()).stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .forEach(recipe -> registry.addRecipe(new SawingEmiRecipe(recipe)));
        if (registryAccess != null) {
            DynamicSawingResolver.collectDynamicRecipeHolders(recipeManager, registryAccess, emiLevel).stream()
                    .filter(recipe -> !recipe.hasUnresolvedOutput())
                    .forEach(recipe -> registry.addRecipe(new SawingEmiRecipe(recipe)));
        }
        recipeManager.getAllRecipesFor(ModRecipeTypes.DISTILLING.get())
                .forEach(recipe -> registry.addRecipe(new DistillingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.DIGESTING.get()).stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .forEach(recipe -> registry.addRecipe(new DigestingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.QUENCHING.get())
                .forEach(recipe -> registry.addRecipe(new QuenchingEmiRecipe(recipe)));
        recipeManager.getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get())
                .forEach(recipe -> registry.addRecipe(new CoreForgingEmiRecipe(recipe)));
    }
}
