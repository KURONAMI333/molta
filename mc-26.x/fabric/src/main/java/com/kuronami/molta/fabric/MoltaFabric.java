package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.fabric.adapter.AnchorCoreChunkSavedData;
import com.kuronami.molta.fabric.adapter.FabricMoltaEvents;
import com.kuronami.molta.fabric.adapter.FabricMoltaNetwork;
import com.kuronami.molta.fabric.adapter.FabricMoltaPlatform;
import com.kuronami.molta.fabric.adapter.FabricMoltaTransfer;
import com.kuronami.molta.fabric.adapter.FabricRegistryBridge;
import com.kuronami.molta.fabric.adapter.FabricTransferRegistration;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.registry.ModRecipeSerializers;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Fabric 26.3 main entrypoint for Molta.
 */
public final class MoltaFabric implements ModInitializer {

    static {
        MoltaTransfer.init(FabricMoltaTransfer.INSTANCE);
        MoltaPlatform.init(FabricMoltaPlatform.INSTANCE);
    }

    @Override
    public void onInitialize() {
        MoltaTransfer.init(FabricMoltaTransfer.INSTANCE);
        MoltaPlatform.init(FabricMoltaPlatform.INSTANCE);

        MoltaConfig.load(FabricLoader.getInstance().getConfigDir());

        FabricRegistryBridge.bootstrap();
        AnchorCoreChunkSavedData.bootstrap();
        registerRecipeSerializers();
        FabricMoltaNetwork.registerCommon();
        FabricTransferRegistration.registerAll();
        FabricMoltaEvents.registerAll();

        Molta.LOGGER.info("Molta initialized (Fabric)");
    }

    private static void registerRecipeSerializers() {
        // Vanilla crafting recipes let DynamicSawingResolver map logs to planks on the client.
        RecipeSynchronization.synchronizeRecipeSerializer(ShapelessRecipe.SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(ShapedRecipe.SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.CRUSHING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.STEAM_SMELTING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.ROLLING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.MELTING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.ALLOYING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.CASTING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.WASHING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.SAWING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.DISTILLING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.DIGESTING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.QUENCHING.get());
        RecipeSynchronization.synchronizeRecipeSerializer(ModRecipeSerializers.CORE_FORGING.get());
    }
}
