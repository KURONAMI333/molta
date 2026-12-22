package com.kuronami.molta.client.particle;

import com.kuronami.molta.registry.ModParticles;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;

public final class ModParticleProviders {

    @FunctionalInterface
    public interface SpriteParticleFactory<T extends ParticleOptions> {
        ParticleProvider<T> create(SpriteSet sprites);
    }

    @FunctionalInterface
    public interface SpriteSetRegistrar {
        <T extends ParticleOptions> void register(
                ParticleType<T> type, SpriteParticleFactory<T> factory);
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
