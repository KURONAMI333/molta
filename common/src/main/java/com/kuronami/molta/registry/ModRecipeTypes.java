package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.recipe.AlloyingRecipe;
import com.kuronami.molta.recipe.CastingRecipe;
import com.kuronami.molta.recipe.CoreForgingRecipe;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.DigestingRecipe;
import com.kuronami.molta.recipe.DistillingRecipe;
import com.kuronami.molta.recipe.MeltingRecipe;
import com.kuronami.molta.recipe.QuenchingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SawingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
import com.kuronami.molta.recipe.WashingRecipe;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

public final class ModRecipeTypes {
    public static final MoltaRegistry<RecipeType<?>> RECIPE_TYPES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<RecipeType<CrushingRecipe>> CRUSHING =
            RECIPE_TYPES.register("crushing", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crushing")));
    public static final MoltaReg<RecipeType<SteamSmeltingRecipe>> STEAM_SMELTING =
            RECIPE_TYPES.register("steam_smelting", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_smelting")));
    public static final MoltaReg<RecipeType<RollingRecipe>> ROLLING =
            RECIPE_TYPES.register("rolling", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "rolling")));
    public static final MoltaReg<RecipeType<MeltingRecipe>> MELTING =
            RECIPE_TYPES.register("melting", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "melting")));
    public static final MoltaReg<RecipeType<AlloyingRecipe>> ALLOYING =
            RECIPE_TYPES.register("alloying", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloying")));
    public static final MoltaReg<RecipeType<CastingRecipe>> CASTING =
            RECIPE_TYPES.register("casting", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "casting")));
    public static final MoltaReg<RecipeType<WashingRecipe>> WASHING =
            RECIPE_TYPES.register("washing", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washing")));
    public static final MoltaReg<RecipeType<SawingRecipe>> SAWING =
            RECIPE_TYPES.register("sawing", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sawing")));
    public static final MoltaReg<RecipeType<DistillingRecipe>> DISTILLING =
            RECIPE_TYPES.register("distilling", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "distilling")));
    public static final MoltaReg<RecipeType<DigestingRecipe>> DIGESTING =
            RECIPE_TYPES.register("digesting", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "digesting")));
    public static final MoltaReg<RecipeType<QuenchingRecipe>> QUENCHING =
            RECIPE_TYPES.register("quenching", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "quenching")));
    public static final MoltaReg<RecipeType<CoreForgingRecipe>> CORE_FORGING =
            RECIPE_TYPES.register("core_forging", () -> simpleType(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "core_forging")));

    private static <T extends Recipe<?>> RecipeType<T> simpleType(ResourceLocation id) {
        final String name = id.toString();
        return new RecipeType<>() {
            @Override
            public String toString() {
                return name;
            }
        };
    }

    private ModRecipeTypes() {
    }

    public static void registerAll(MoltaRegistrar<RecipeType<?>> registrar) {
        RECIPE_TYPES.registerAll(registrar);
    }
}
