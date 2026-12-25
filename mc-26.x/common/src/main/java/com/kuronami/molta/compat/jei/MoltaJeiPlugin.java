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
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.recipe.DynamicSawingResolver;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.MoltaClientRecipeCache;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModRecipeTypes;
import com.kuronami.molta.registry.menu.ModMenus;
import com.kuronami.molta.registry.menu.SteamCrafterMenu;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class MoltaJeiPlugin implements IModPlugin {
    public static final IRecipeHolderType<CrushingRecipe> CRUSHING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "crushing"));
    public static final IRecipeHolderType<SteamSmeltingRecipe> STEAM_SMELTING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "steam_smelting"));
    public static final IRecipeHolderType<RollingRecipe> ROLLING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "rolling"));
    public static final IRecipeHolderType<MeltingRecipe> MELTING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "melting"));
    public static final IRecipeHolderType<AlloyingRecipe> ALLOYING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "alloying"));
    public static final IRecipeHolderType<CastingRecipe> CASTING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "casting"));
    public static final IRecipeHolderType<WashingRecipe> WASHING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "washing"));
    public static final IRecipeHolderType<SawingRecipe> SAWING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "sawing"));
    public static final IRecipeHolderType<DistillingRecipe> DISTILLING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "distilling"));
    public static final IRecipeHolderType<DigestingRecipe> DIGESTING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "digesting"));
    public static final IRecipeHolderType<QuenchingRecipe> QUENCHING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "quenching"));
    public static final IRecipeHolderType<CoreForgingRecipe> CORE_FORGING_TYPE =
            IRecipeHolderType.create(
                    Identifier.fromNamespaceAndPath(Molta.MODID, "core_forging"));

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Molta.MODID, Molta.MODID);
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
        var registryAccess = level.registryAccess();
        registration.addRecipes(CRUSHING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.CRUSHING.get()).stream()
                        .filter(holder -> !holder.value().hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(STEAM_SMELTING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.STEAM_SMELTING.get()));
        registration.addRecipes(ROLLING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.ROLLING.get()).stream()
                        .filter(holder -> !holder.value().hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(MELTING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.MELTING.get()).stream()
                        .filter(holder -> CompatMetalVisibility.isMeltingVisible(
                                registryAccess, holder.value()))
                        .toList());
        registration.addRecipes(ALLOYING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.ALLOYING.get()).stream()
                        .filter(holder -> CompatMetalVisibility.isAlloyingVisible(
                                registryAccess, holder.value()))
                        .toList());
        registration.addRecipes(CASTING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.CASTING.get()).stream()
                        .filter(holder -> !holder.value().resolveResult(level).isEmpty())
                        .toList());
        registration.addRecipes(WASHING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.WASHING.get()).stream()
                        .filter(holder -> !holder.value().hasUnresolvedOutput())
                        .toList());
        List<RecipeHolder<SawingRecipe>> sawingRecipes = new ArrayList<>(
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.SAWING.get()));
        sawingRecipes.addAll(DynamicSawingResolver.collectDynamicRecipeHolders(
                MoltaClientRecipeCache.all(), level));
        registration.addRecipes(SAWING_TYPE, sawingRecipes.stream()
                .filter(holder -> !holder.value().hasUnresolvedOutput())
                .toList());
        registration.addRecipes(DISTILLING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.DISTILLING.get()));
        registration.addRecipes(DIGESTING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.DIGESTING.get()).stream()
                        .filter(holder -> !holder.value().hasUnresolvedOutput())
                        .toList());
        registration.addRecipes(QUENCHING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.QUENCHING.get()));
        registration.addRecipes(CORE_FORGING_TYPE,
                MoltaClientRecipeCache.getAllOfType(ModRecipeTypes.CORE_FORGING.get()));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        var provider = minecraft.level.registryAccess();
        List<ItemStack> hiddenItems = CompatMetalVisibility.hiddenBucketItems(provider).stream()
                .map(ItemStack::new)
                .toList();
        List<Fluid> hiddenFluids = CompatMetalVisibility.hiddenFluids(provider);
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
        registration.addCraftingStation(CRUSHING_TYPE, ModBlocks.STEAM_CRUSHER.get());
        registration.addCraftingStation(STEAM_SMELTING_TYPE, ModBlocks.STEAM_FURNACE.get());
        registration.addCraftingStation(ROLLING_TYPE, ModBlocks.STEAM_ROLLER.get());
        registration.addCraftingStation(MELTING_TYPE, ModBlocks.CRUCIBLE_MELTER.get());
        registration.addCraftingStation(ALLOYING_TYPE, ModBlocks.ALLOY_MIXER.get());
        registration.addCraftingStation(CASTING_TYPE, ModBlocks.CASTING_STAMPER.get());
        registration.addCraftingStation(RecipeTypes.SMELTING, ModBlocks.STEAM_FURNACE.get());
        registration.addCraftingStation(WASHING_TYPE, ModBlocks.ORE_WASHER.get());
        registration.addCraftingStation(SAWING_TYPE, ModBlocks.STEAM_SAW.get());
        registration.addCraftingStation(DISTILLING_TYPE, ModBlocks.DISTILLATION_ALEMBIC.get());
        registration.addCraftingStation(DIGESTING_TYPE, ModBlocks.STEAM_DIGESTER.get());
        registration.addCraftingStation(QUENCHING_TYPE, ModBlocks.QUENCHING_BATH.get());
        registration.addCraftingStation(CORE_FORGING_TYPE,
                ModBlocks.MAGMA_CORE_CONTROLLER.get());
        registration.addCraftingStation(RecipeTypes.STONECUTTING, ModBlocks.STEAM_SAW.get());
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.STEAM_CRAFTER.get());
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        var transferHelper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new IRecipeTransferInfo<SteamCrafterMenu, RecipeHolder<CraftingRecipe>>() {
            @Override
            public Class<? extends SteamCrafterMenu> getContainerClass() {
                return SteamCrafterMenu.class;
            }

            @Override
            public Optional<MenuType<SteamCrafterMenu>> getMenuType() {
                return Optional.of(ModMenus.STEAM_CRAFTER.get());
            }

            @Override
            public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
                return RecipeTypes.CRAFTING;
            }

            @Override
            public boolean canHandle(SteamCrafterMenu container, RecipeHolder<CraftingRecipe> recipe) {
                return !container.isPatternLocked();
            }

            @Override
            @Nullable
            public IRecipeTransferError getHandlingError(SteamCrafterMenu container, RecipeHolder<CraftingRecipe> recipe) {
                return container.isPatternLocked() ? transferHelper.createInternalError() : null;
            }

            @Override
            public List<Slot> getRecipeSlots(SteamCrafterMenu container, RecipeHolder<CraftingRecipe> recipe) {
                List<Slot> slots = new ArrayList<>(SteamCrafterMenu.GHOST_SLOTS);
                for (int i = SteamCrafterMenu.CRAFT_SLOT_START; i < SteamCrafterMenu.CRAFT_SLOT_END; i++) {
                    slots.add(container.getSlot(i));
                }
                return slots;
            }

            @Override
            public List<Slot> getInventorySlots(SteamCrafterMenu container, RecipeHolder<CraftingRecipe> recipe) {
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
