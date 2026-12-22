package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import com.kuronami.molta.fabric.client.FabricForgedGlassBakedModel;
import com.kuronami.molta.fabric.client.FabricMoltaClientEvents;
import com.kuronami.molta.fabric.client.FabricMoltaClientNetwork;
import com.kuronami.molta.fabric.client.FabricMoltaClientPlatform;
import com.kuronami.molta.platform.MoltaClientPlatform;
import net.fabricmc.api.ClientModInitializer;

/**
 * Fabric 1.21.1 client entrypoint for Molta.
 */
public final class MoltaFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        MoltaClientPlatform.init(FabricMoltaClientPlatform.INSTANCE);
        FabricMoltaClientNetwork.registerClient();
        FabricForgedGlassBakedModel.registerModelPlugin();
        FabricMoltaClientEvents.registerAll();
        Molta.LOGGER.info("Molta client initialized (Fabric)");
    }
}
