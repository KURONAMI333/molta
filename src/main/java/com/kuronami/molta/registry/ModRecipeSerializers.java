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
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Molta.MODID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrushingRecipe>> CRUSHING =
            RECIPE_SERIALIZERS.register("crushing", CrushingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SteamSmeltingRecipe>> STEAM_SMELTING =
            RECIPE_SERIALIZERS.register("steam_smelting", SteamSmeltingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RollingRecipe>> ROLLING =
            RECIPE_SERIALIZERS.register("rolling", RollingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MeltingRecipe>> MELTING =
            RECIPE_SERIALIZERS.register("melting", MeltingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AlloyingRecipe>> ALLOYING =
            RECIPE_SERIALIZERS.register("alloying", AlloyingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CastingRecipe>> CASTING =
            RECIPE_SERIALIZERS.register("casting", CastingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<WashingRecipe>> WASHING =
            RECIPE_SERIALIZERS.register("washing", WashingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SawingRecipe>> SAWING =
            RECIPE_SERIALIZERS.register("sawing", SawingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<DistillingRecipe>> DISTILLING =
            RECIPE_SERIALIZERS.register("distilling", DistillingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<QuenchingRecipe>> QUENCHING =
            RECIPE_SERIALIZERS.register("quenching", QuenchingRecipe.Serializer::new);
    public static final net.neoforged.neoforge.registries.DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CoreForgingRecipe>> CORE_FORGING =
            RECIPE_SERIALIZERS.register("core_forging", CoreForgingRecipe.Serializer::new);

    private ModRecipeSerializers() {
    }

    public static void register(IEventBus modEventBus) {
        RECIPE_SERIALIZERS.register(modEventBus);
    }
}
