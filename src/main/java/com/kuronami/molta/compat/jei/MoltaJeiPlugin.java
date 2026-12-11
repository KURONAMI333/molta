package com.kuronami.molta.compat.jei;

import com.kuronami.molta.Molta;
import com.kuronami.molta.client.AlloyMixerScreen;
import com.kuronami.molta.client.CastingStamperScreen;
import com.kuronami.molta.client.CrucibleMelterScreen;
import com.kuronami.molta.client.SteamCrusherScreen;
import com.kuronami.molta.client.SteamFurnaceScreen;
import com.kuronami.molta.client.SteamRollerScreen;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.registry.ModBlocks;
import com.kuronami.molta.registry.ModRecipeTypes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

@JeiPlugin
public class MoltaJeiPlugin implements IModPlugin {
    public static final RecipeType<RecipeHolder<CrushingRecipe>> CRUSHING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crushing"));
    public static final RecipeType<RecipeHolder<SteamSmeltingRecipe>> STEAM_SMELTING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_smelting"));
    public static final RecipeType<RecipeHolder<RollingRecipe>> ROLLING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "rolling"));
    public static final RecipeType<RecipeHolder<MeltingRecipe>> MELTING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting"));
    public static final RecipeType<RecipeHolder<AlloyingRecipe>> ALLOYING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying"));
    public static final RecipeType<RecipeHolder<CastingRecipe>> CASTING_TYPE =
            RecipeType.createRecipeHolderType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting"));

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, Molta.MODID);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        IDrawableStatic arrow = guiHelper.getRecipeArrow();
        registration.addRecipeCategories(
                new CrushingCategory(CRUSHING_TYPE,
                        Component.translatable("jei.molta.crushing"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_CRUSHER.get())),
                        arrow),
                new SteamSmeltingCategory(STEAM_SMELTING_TYPE,
                        Component.translatable("jei.molta.steam_smelting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_FURNACE.get())),
                        arrow, guiHelper.getRecipePlusSign()),
                new RollingCategory(ROLLING_TYPE,
                        Component.translatable("jei.molta.rolling"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.STEAM_ROLLER.get())),
                        arrow),
                new MeltingCategory(MELTING_TYPE,
                        Component.translatable("jei.molta.melting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.CRUCIBLE_MELTER.get())),
                        arrow),
                new AlloyingCategory(ALLOYING_TYPE,
                        Component.translatable("jei.molta.alloying"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.ALLOY_MIXER.get())),
                        arrow),
                new CastingCategory(CASTING_TYPE,
                        Component.translatable("jei.molta.casting"),
                        guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.CASTING_STAMPER.get())),
                        arrow));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var recipeManager = level.getRecipeManager();
        registration.addRecipes(CRUSHING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.CRUSHING.get()));
        registration.addRecipes(STEAM_SMELTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.STEAM_SMELTING.get()));
        registration.addRecipes(ROLLING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.ROLLING.get()));
        registration.addRecipes(MELTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.MELTING.get()));
        registration.addRecipes(ALLOYING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.ALLOYING.get()));
        registration.addRecipes(CASTING_TYPE,
                recipeManager.getAllRecipesFor(ModRecipeTypes.CASTING.get()));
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
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(SteamCrusherScreen.class, 76, 35, 22, 16, CRUSHING_TYPE);
        registration.addRecipeClickArea(SteamFurnaceScreen.class, 76, 35, 22, 16, STEAM_SMELTING_TYPE);
        registration.addRecipeClickArea(SteamRollerScreen.class, 76, 35, 22, 16, ROLLING_TYPE);
        registration.addRecipeClickArea(CrucibleMelterScreen.class, 76, 35, 22, 16, MELTING_TYPE);
        registration.addRecipeClickArea(AlloyMixerScreen.class, 84, 35, 22, 16, ALLOYING_TYPE);
        registration.addRecipeClickArea(CastingStamperScreen.class, 84, 35, 22, 16, CASTING_TYPE);
    }
}
