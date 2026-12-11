package com.kuronami.molta;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Molta.MODID)
public final class Molta {
    public static final String MODID = "molta";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Molta(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Molta initialized");
    }
}
