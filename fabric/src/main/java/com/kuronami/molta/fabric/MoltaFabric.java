package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.fabric.adapter.FabricMoltaEvents;
import com.kuronami.molta.fabric.adapter.FabricMoltaNetwork;
import com.kuronami.molta.fabric.adapter.FabricMoltaPlatform;
import com.kuronami.molta.fabric.adapter.FabricMoltaTransfer;
import com.kuronami.molta.fabric.adapter.FabricRegistryBridge;
import com.kuronami.molta.fabric.adapter.FabricTransferRegistration;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaTransfer;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import net.fabricmc.api.ModInitializer;
import net.neoforged.fml.config.ModConfig;

/**
 * Fabric 1.21.1 main entrypoint for Molta.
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

        NeoForgeConfigRegistry.INSTANCE.register(Molta.MODID, ModConfig.Type.COMMON, MoltaConfig.spec());

        FabricRegistryBridge.bootstrap();
        FabricMoltaNetwork.registerCommon();
        FabricTransferRegistration.registerAll();
        FabricMoltaEvents.registerAll();

        Molta.LOGGER.info("Molta initialized (Fabric)");
    }
}
