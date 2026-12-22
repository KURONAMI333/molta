package com.kuronami.molta.client.particle;

import com.kuronami.molta.registry.ModParticles;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;

public final class ModParticleProviders {

    @FunctionalInterface
    public interface SpriteSetRegistrar {
        <T extends ParticleOptions> void register(
                ParticleType<T> type, ParticleEngine.SpriteParticleRegistration<T> registration);
    }

    private ModParticleProviders() {
    }

    public static void registerProviders(SpriteSetRegistrar registrar) {
        registrar.register(ModParticles.STEAM_JET.get(), SteamJetParticle.Provider::new);
        registrar.register(ModParticles.STEAM_WISP.get(), SteamWispParticle.Provider::new);
        registrar.register(ModParticles.FORGE_SPARK.get(), ForgeSparkParticle.Provider::new);
        registrar.register(ModParticles.MOLTEN_DROP.get(), MoltenDropParticle.Provider::new);
        registrar.register(ModParticles.PRESSURE_RING.get(), PressureRingParticle.Provider::new);
        registrar.register(ModParticles.EMBER_MOTE.get(), EmberMoteParticle.Provider::new);
    }
}
