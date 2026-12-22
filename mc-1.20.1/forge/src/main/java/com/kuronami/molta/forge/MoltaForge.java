package com.kuronami.molta.forge;

import com.kuronami.molta.Molta;
import com.kuronami.molta.config.MoltaConfig;
import com.kuronami.molta.forge.adapter.ForgeMoltaClientPlatform;
import com.kuronami.molta.forge.adapter.ForgeMoltaNetwork;
import com.kuronami.molta.forge.adapter.ForgeMoltaPlatform;
import com.kuronami.molta.forge.adapter.ForgeMoltaTransfer;
import com.kuronami.molta.forge.adapter.ForgeRegistryBridge;
import com.kuronami.molta.platform.MoltaClientPlatform;
import com.kuronami.molta.platform.MoltaPlatform;
import com.kuronami.molta.transfer.MoltaTransfer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Molta.MODID)
public final class MoltaForge {

    public MoltaForge() {
        MoltaTransfer.init(ForgeMoltaTransfer.INSTANCE);
        MoltaPlatform.init(ForgeMoltaPlatform.INSTANCE);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MoltaClientPlatform.init(ForgeMoltaClientPlatform.INSTANCE);
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, MoltaConfig.spec());
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ForgeRegistryBridge.bootstrap(modEventBus);
        ForgeMoltaNetwork.registerPayloads();
        Molta.LOGGER.info("Molta initialized (Forge 1.20.1)");
    }
}
