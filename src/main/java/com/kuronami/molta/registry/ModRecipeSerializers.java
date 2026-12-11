package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.recipe.CrushingRecipe;
import com.kuronami.molta.recipe.RollingRecipe;
import com.kuronami.molta.recipe.SteamSmeltingRecipe;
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

    private ModRecipeSerializers() {
    }

    public static void register(IEventBus modEventBus) {
        RECIPE_SERIALIZERS.register(modEventBus);
    }
}
