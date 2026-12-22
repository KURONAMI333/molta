package com.kuronami.molta.neoforge.adapter;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 26.1.2/26.2 shape: server configs are synced to clients under {@link ModConfig.Type#SERVER}. */
public final class MoltaConfigRegistration {

    private MoltaConfigRegistration() {
    }

    public static void register(ModContainer container, ModConfigSpec spec) {
        container.registerConfig(ModConfig.Type.SERVER, spec);
    }
}
