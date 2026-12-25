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
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ModRecipeSerializers {
    public static final MoltaRegistry<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<RecipeSerializer<CrushingRecipe>> CRUSHING =
            RECIPE_SERIALIZERS.register("crushing", CrushingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<SteamSmeltingRecipe>> STEAM_SMELTING =
            RECIPE_SERIALIZERS.register("steam_smelting", SteamSmeltingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<RollingRecipe>> ROLLING =
            RECIPE_SERIALIZERS.register("rolling", RollingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<MeltingRecipe>> MELTING =
            RECIPE_SERIALIZERS.register("melting", MeltingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<AlloyingRecipe>> ALLOYING =
            RECIPE_SERIALIZERS.register("alloying", AlloyingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<CastingRecipe>> CASTING =
            RECIPE_SERIALIZERS.register("casting", CastingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<WashingRecipe>> WASHING =
            RECIPE_SERIALIZERS.register("washing", WashingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<SawingRecipe>> SAWING =
            RECIPE_SERIALIZERS.register("sawing", SawingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<DistillingRecipe>> DISTILLING =
            RECIPE_SERIALIZERS.register("distilling", DistillingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<DigestingRecipe>> DIGESTING =
            RECIPE_SERIALIZERS.register("digesting", DigestingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<QuenchingRecipe>> QUENCHING =
            RECIPE_SERIALIZERS.register("quenching", QuenchingRecipe.Serializer::create);
    public static final MoltaReg<RecipeSerializer<CoreForgingRecipe>> CORE_FORGING =
            RECIPE_SERIALIZERS.register("core_forging", CoreForgingRecipe.Serializer::create);

    private ModRecipeSerializers() {
    }

    public static void registerAll(MoltaRegistrar<RecipeSerializer<?>> registrar) {
        RECIPE_SERIALIZERS.registerAll(registrar);
    }
}
