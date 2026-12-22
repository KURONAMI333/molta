package com.kuronami.molta.neoforge;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.neoforge.adapter.MoltaConfigRegistration;
import com.kuronami.molta.neoforge.adapter.NeoMoltaClientPlatform;
import com.kuronami.molta.neoforge.adapter.MoltaNeoForgeClientRegistration;
import com.kuronami.molta.neoforge.adapter.NeoMoltaNetwork;
import com.kuronami.molta.neoforge.adapter.NeoMoltaPlatform;
import com.kuronami.molta.neoforge.adapter.NeoMoltaTransfer;
import com.kuronami.molta.neoforge.adapter.NeoRegistryBridge;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(Molta.MODID)
public final class MoltaNeoForge {

    static {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
    }

    public MoltaNeoForge(IEventBus modEventBus, ModContainer modContainer) {
        MoltaTransfer.init(NeoMoltaTransfer.INSTANCE);
        MoltaPlatform.init(NeoMoltaPlatform.INSTANCE);
        if (FMLEnvironment.getDist().isClient()) {
            MoltaClientPlatform.init(NeoMoltaClientPlatform.INSTANCE);
            MoltaNeoForgeClientRegistration.init(modEventBus);
        }
        MoltaConfigRegistration.register(modContainer, MoltaConfig.spec());
        NeoRegistryBridge.bootstrap(modEventBus);
        modEventBus.addListener(NeoMoltaNetwork::registerPayloads);
        Molta.LOGGER.info("Molta initialized (NeoForge)");
    }
}
