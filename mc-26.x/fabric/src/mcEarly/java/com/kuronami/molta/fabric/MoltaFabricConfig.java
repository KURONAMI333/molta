package com.kuronami.molta.fabric;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.neoforged.fml.config.ModConfig;

/** 26.1.2/26.2 shape: forge config api port v5 with NeoForge's ModConfig.Type. */
public final class MoltaFabricConfig {
    private MoltaFabricConfig() {
    }

    public static void register() {
        ConfigRegistry.INSTANCE.register(Molta.MODID, ModConfig.Type.SERVER, MoltaConfig.spec());
    }
}
