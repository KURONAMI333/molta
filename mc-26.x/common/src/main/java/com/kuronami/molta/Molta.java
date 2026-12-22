package com.kuronami.molta;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Loader-neutral identity constants for Molta.
 * Loader-specific entrypoints live in {@code com.kuronami.molta.neoforge.MoltaNeoForge}
 * and {@code com.kuronami.molta.fabric.MoltaFabric}.
 */
public final class Molta {
    public static final String MODID = "molta";
    public static final Logger LOGGER = LogUtils.getLogger();

    private Molta() {
    }
}
