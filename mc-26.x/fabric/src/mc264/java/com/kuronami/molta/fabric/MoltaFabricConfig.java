package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;

/** 26.4 shape: forge config api port v6 with its own ModConfig.Type. */
public final class MoltaFabricConfig {
    private MoltaFabricConfig() {
    }

    public static void register() {
        ConfigRegistry.INSTANCE.register(Molta.MODID, ModConfig.Type.SYNCED, MoltaConfig.spec());
    }
}
