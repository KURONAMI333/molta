package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import net.fabricmc.api.ModInitializer;

/**
 * Placeholder Fabric entrypoint (Phase 2-A skeleton; full Fabric adapters land in Phase 2-B).
 */
public final class MoltaFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Molta.LOGGER.info("Molta Fabric entrypoint placeholder initialized");
    }
}
