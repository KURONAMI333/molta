package com.kuronami.molta.compat.jei;

import com.kuronami.molta.Molta;
import com.kuronami.molta.compat.CompatMetalVisibility;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.client.AlloyMixerScreen;
import com.kuronami.molta.client.CastingStamperScreen;
import com.kuronami.molta.client.CrucibleMelterScreen;
import com.kuronami.molta.client.SteamCrusherScreen;
import com.kuronami.molta.client.SteamFurnaceScreen;
import com.kuronami.molta.client.SteamRollerScreen;
import com.kuronami.molta.client.OreWasherScreen;
import com.kuronami.molta.client.SteamSawScreen;
import com.kuronami.molta.client.DistillationAlembicScreen;
import com.kuronami.molta.client.QuenchingBathScreen;
import com.kuronami.molta.client.SteamCrafterScreen;
import com.kuronami.molta.client.SteamDigesterScreen;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.DynamicSawingResolver;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class MoltaJeiPlugin implements IModPlugin {
    public static final RecipeType<CrushingRecipe> CRUSHING_TYPE =
            RecipeType.create(Molta.MODID, "crushing", CrushingRecipe.class);
    public static final RecipeType<SteamSmeltingRecipe> STEAM_SMELTING_TYPE =
            RecipeType.create(Molta.MODID, "steam_smelting", SteamSmeltingRecipe.class);
    public static final RecipeType<RollingRecipe> ROLLING_TYPE =
            RecipeType.create(Molta.MODID, "rolling", RollingRecipe.class);
    public static final RecipeType<MeltingRecipe> MELTING_TYPE =
            RecipeType.create(Molta.MODID, "melting", MeltingRecipe.class);
    public static final RecipeType<AlloyingRecipe> ALLOYING_TYPE =
            RecipeType.create(Molta.MODID, "alloying", AlloyingRecipe.class);
    public static final RecipeType<CastingRecipe> CASTING_TYPE =
            RecipeType.create(Molta.MODID, "casting", CastingRecipe.class);
    public static final RecipeType<WashingRecipe> WASHING_TYPE =
            RecipeType.create(Molta.MODID, "washing", WashingRecipe.class);
    public static final RecipeType<SawingRecipe> SAWING_TYPE =
            RecipeType.create(Molta.MODID, "sawing", SawingRecipe.class);
    public static final RecipeType<DistillingRecipe> DISTILLING_TYPE =
            RecipeType.create(Molta.MODID, "distilling", DistillingRecipe.class);
    public static final RecipeType<DigestingRecipe> DIGESTING_TYPE =
            RecipeType.create(Molta.MODID, "digesting", DigestingRecipe.class);
    public static final RecipeType<QuenchingRecipe> QUENCHING_TYPE =
            RecipeType.create(Molta.MODID, "quenching", QuenchingRecipe.class);
    public static final RecipeType<CoreForgingRecipe> CORE_FORGING_TYPE =
            RecipeType.create(Molta.MODID, "core_forging", CoreForgingRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(Molta.MODID, Molta.MODID);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        MoltaJeiCard card = new MoltaJeiCard(guiHelper);
        registration.addRecipeCategories(
                new CrushingCategory(CRUSHING_TYPE,
                        Component.translatable("jei.molta.crushing"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_CRUSHER.get())),
                        card),
                new SteamSmeltingCategory(STEAM_SMELTING_TYPE,
                        Component.translatable("jei.molta.steam_smelting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_FURNACE.get())),
                        card),
                new RollingCategory(ROLLING_TYPE,
                        Component.translatable("jei.molta.rolling"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_ROLLER.get())),
                        card),
                new MeltingCategory(MELTING_TYPE,
                        Component.translatable("jei.molta.melting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.CRUCIBLE_MELTER.get())),
                        card),
                new AlloyingCategory(ALLOYING_TYPE,
                        Component.translatable("jei.molta.alloying"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.ALLOY_MIXER.get())),
                        card),
                new CastingCategory(CASTING_TYPE,
                        Component.translatable("jei.molta.casting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.CASTING_STAMPER.get())),
                        card),
                new WashingCategory(WASHING_TYPE,
                        Component.translatable("jei.molta.washing"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.ORE_WASHER.get())),
                        card),
                new SawingCategory(SAWING_TYPE,
                        Component.translatable("jei.molta.sawing"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_SAW.get())),
                        card),
                new DistillingCategory(DISTILLING_TYPE,
                        Component.translatable("jei.molta.distilling"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.DISTILLATION_ALEMBIC.get())),
                        card),
                new DigestingCategory(DIGESTING_TYPE,
                        Component.translatable("jei.molta.digesting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_DIGESTER.get())),
                        card),
                new QuenchingCategory(QUENCHING_TYPE,
                        Component.translatable("jei.molta.quenching"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.QUENCHING_BATH.get())),
                        card),
                new CoreForgingCategory(CORE_FORGING_TYPE,
                        Component.translatable("jei.molta.core_forging"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.MAGMA_CORE_CONTROLLER.get())),
                        card));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var recipeManager = level.getRecipeManager();
        registration.addRecipes(CRUSHING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.CRUSHING.get()).stream()
                        .filter(recipe -> !recipe.hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(STEAM_SMELTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get()));
        registration.addRecipes(ROLLING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.ROLLING.get()).stream()
                        .filter(recipe -> !recipe.hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(MELTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.MELTING.get()).stream()
                        .filter(recipe -> CompatMetalVisibility.isMeltingVisible(recipe))
                        .toList());
        registration.addRecipes(ALLOYING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.ALLOYING.get()).stream()
                        .filter(recipe -> CompatMetalVisibility.isAlloyingVisible(recipe))
                        .toList());
        registration.addRecipes(CASTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.CASTING.get()).stream()
                        .filter(recipe -> !recipe.resolveResult(level).isEmpty())
                        .toList());
        registration.addRecipes(WASHING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.WASHING.get()).stream()
                        .filter(recipe -> !recipe.hasUnresolvedOutput())
                        .toList());
        List<SawingRecipe> sawingRecipes = new ArrayList<>(
                recipeManager.getAllRecipesFor(ModRecipeTypes.SAWING.get()));
        sawingRecipes.addAll(DynamicSawingResolver.collectDynamicRecipeHolders(
                recipeManager, level.registryAccess(), level));
        registration.addRecipes(SAWING_TYPE, sawingRecipes.stream()
                .filter(recipe -> !recipe.hasUnresolvedOutput())
                .toList());
        registration.addRecipes(DISTILLING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.DISTILLING.get()));
        registration.addRecipes(DIGESTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.DIGESTING.get()).stream()
                        .filter(recipe -> !recipe.hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(QUENCHING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.QUENCHING.get()));
        registration.addRecipes(CORE_FORGING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.CORE_FORGING.get()));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        List<ItemStack> hiddenItems = CompatMetalVisibility.hiddenBucketItems().stream()
                .map(ItemStack::new)
                .toList();
        List<Fluid> hiddenFluids = CompatMetalVisibility.hiddenFluids();
        if (!hiddenItems.isEmpty()) {
            jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(
                    VanillaTypes.ITEM_STACK, hiddenItems);
        }
        if (!hiddenFluids.isEmpty()) {
            MoltaClientPlatform.get().hideFluidsInJei(jeiRuntime, hiddenFluids);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(CRUSHING_TYPE, ModBlocks.STEAM_CRUSHER.get());
        registration.addRecipeCatalysts(STEAM_SMELTING_TYPE, ModBlocks.STEAM_FURNACE.get());
        registration.addRecipeCatalysts(ROLLING_TYPE, ModBlocks.STEAM_ROLLER.get());
        registration.addRecipeCatalysts(MELTING_TYPE, ModBlocks.CRUCIBLE_MELTER.get());
        registration.addRecipeCatalysts(ALLOYING_TYPE, ModBlocks.ALLOY_MIXER.get());
        registration.addRecipeCatalysts(CASTING_TYPE, ModBlocks.CASTING_STAMPER.get());
        registration.addRecipeCatalysts(RecipeTypes.SMELTING, ModBlocks.STEAM_FURNACE.get());
        registration.addRecipeCatalysts(WASHING_TYPE, ModBlocks.ORE_WASHER.get());
        registration.addRecipeCatalysts(SAWING_TYPE, ModBlocks.STEAM_SAW.get());
        registration.addRecipeCatalysts(DISTILLING_TYPE, ModBlocks.DISTILLATION_ALEMBIC.get());
        registration.addRecipeCatalysts(DIGESTING_TYPE, ModBlocks.STEAM_DIGESTER.get());
        registration.addRecipeCatalysts(QUENCHING_TYPE, ModBlocks.QUENCHING_BATH.get());
        registration.addRecipeCatalysts(CORE_FORGING_TYPE,
                ModBlocks.MAGMA_CORE_CONTROLLER.get());
        registration.addRecipeCatalysts(RecipeTypes.STONECUTTING, ModBlocks.STEAM_SAW.get());
        registration.addRecipeCatalysts(RecipeTypes.CRAFTING, ModBlocks.STEAM_CRAFTER.get());
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        var transferHelper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new IRecipeTransferInfo<SteamCrafterMenu, CraftingRecipe>() {
            @Override
            public Class<? extends SteamCrafterMenu> getContainerClass() {
                return SteamCrafterMenu.class;
            }

            @Override
            public Optional<MenuType<SteamCrafterMenu>> getMenuType() {
                return Optional.of(ModMenus.STEAM_CRAFTER.get());
            }

            @Override
            public RecipeType<CraftingRecipe> getRecipeType() {
                return RecipeTypes.CRAFTING;
            }

            @Override
            public boolean canHandle(SteamCrafterMenu container, CraftingRecipe recipe) {
                return !container.isPatternLocked();
            }

            @Override
            @Nullable
            public IRecipeTransferError getHandlingError(SteamCrafterMenu container, CraftingRecipe recipe) {
                return container.isPatternLocked() ? transferHelper.createInternalError() : null;
            }

            @Override
            public List<Slot> getRecipeSlots(SteamCrafterMenu container, CraftingRecipe recipe) {
                List<Slot> slots = new ArrayList<>(SteamCrafterMenu.GHOST_SLOTS);
                for (int i = SteamCrafterMenu.CRAFT_SLOT_START; i < SteamCrafterMenu.CRAFT_SLOT_END; i++) {
                    slots.add(container.getSlot(i));
                }
                return slots;
            }

            @Override
            public List<Slot> getInventorySlots(SteamCrafterMenu container, CraftingRecipe recipe) {
                List<Slot> slots = new ArrayList<>(36);
                for (int i = SteamCrafterMenu.PLAYER_START; i < container.slots.size(); i++) {
                    slots.add(container.getSlot(i));
                }
                return slots;
            }
        });
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(SteamCrusherScreen.class, 76, 35, 22, 16, CRUSHING_TYPE);
        registration.addRecipeClickArea(SteamFurnaceScreen.class, 76, 35, 22, 16, STEAM_SMELTING_TYPE);
        registration.addRecipeClickArea(SteamRollerScreen.class, 76, 35, 22, 16, ROLLING_TYPE);
        registration.addRecipeClickArea(CrucibleMelterScreen.class, 76, 35, 22, 16, MELTING_TYPE);
        registration.addRecipeClickArea(AlloyMixerScreen.class, 84, 35, 22, 16, ALLOYING_TYPE);
        registration.addRecipeClickArea(CastingStamperScreen.class, 84, 35, 22, 16, CASTING_TYPE);
        registration.addRecipeClickArea(OreWasherScreen.class, 73, 35, 23, 17, WASHING_TYPE);
        registration.addRecipeClickArea(SteamSawScreen.class, 68, 35, 23, 17, SAWING_TYPE);
        registration.addRecipeClickArea(DistillationAlembicScreen.class, 74, 36, 23, 17, DISTILLING_TYPE);
        registration.addRecipeClickArea(SteamDigesterScreen.class, 74, 35, 23, 17, DIGESTING_TYPE);
        registration.addRecipeClickArea(QuenchingBathScreen.class, 74, 36, 23, 17, QUENCHING_TYPE);
        registration.addRecipeClickArea(SteamCrafterScreen.class, 86, 38, 23, 17, RecipeTypes.CRAFTING);
    }
}
