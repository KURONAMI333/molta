package com.kuronami.molta.neoforge.adapter;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 26.3+ shape: synced configs have their own {@link ModConfig.Type#SYNCED}. */
public final class MoltaConfigRegistration {

    private MoltaConfigRegistration() {
    }

    public static void register(ModContainer container, ModConfigSpec spec) {
        container.registerConfig(ModConfig.Type.SYNCED, spec);
    }
}
