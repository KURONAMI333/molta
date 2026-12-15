package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Molta.MODID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<CrushingRecipe>> CRUSHING =
            RECIPE_TYPES.register("crushing", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crushing")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<SteamSmeltingRecipe>> STEAM_SMELTING =
            RECIPE_TYPES.register("steam_smelting", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_smelting")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<RollingRecipe>> ROLLING =
            RECIPE_TYPES.register("rolling", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "rolling")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<MeltingRecipe>> MELTING =
            RECIPE_TYPES.register("melting", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<AlloyingRecipe>> ALLOYING =
            RECIPE_TYPES.register("alloying", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<CastingRecipe>> CASTING =
            RECIPE_TYPES.register("casting", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<WashingRecipe>> WASHING =
            RECIPE_TYPES.register("washing", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<SawingRecipe>> SAWING =
            RECIPE_TYPES.register("sawing", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sawing")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<DistillingRecipe>> DISTILLING =
            RECIPE_TYPES.register("distilling", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "distilling")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<QuenchingRecipe>> QUENCHING =
            RECIPE_TYPES.register("quenching", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "quenching")));
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeType<?>, RecipeType<CoreForgingRecipe>> CORE_FORGING =
            RECIPE_TYPES.register("core_forging", () -> RecipeType.simple(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "core_forging")));

    private ModRecipeTypes() {
    }

    public static void register(IEventBus modEventBus) {
        RECIPE_TYPES.register(modEventBus);
    }
}
