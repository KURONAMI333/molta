package com.kuronami.molta.client.particle;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.ModParticles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = Molta.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModParticleProviders {
    private ModParticleProviders() {
    }

    @SubscribeEvent
    public static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.STEAM_JET.get(), SteamJetParticle.Provider::new);
        event.registerSpriteSet(ModParticles.STEAM_WISP.get(), SteamWispParticle.Provider::new);
        event.registerSpriteSet(ModParticles.FORGE_SPARK.get(), ForgeSparkParticle.Provider::new);
        event.registerSpriteSet(ModParticles.MOLTEN_DROP.get(), MoltenDropParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PRESSURE_RING.get(), PressureRingParticle.Provider::new);
        event.registerSpriteSet(ModParticles.EMBER_MOTE.get(), EmberMoteParticle.Provider::new);
    }
}
