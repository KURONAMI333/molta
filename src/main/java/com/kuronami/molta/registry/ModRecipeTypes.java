package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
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

    private ModRecipeTypes() {
    }

    public static void register(IEventBus modEventBus) {
        RECIPE_TYPES.register(modEventBus);
    }
}
