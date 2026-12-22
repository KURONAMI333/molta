package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.neoforge.adapter.NeoFluidRegistrar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SteamFluidClient {

    private SteamFluidClient() {
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        NeoFluidRegistrar.registerClientExtensions(event);
    }
}
