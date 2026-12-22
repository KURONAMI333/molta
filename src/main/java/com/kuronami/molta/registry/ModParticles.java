package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;

public final class ModParticles {
    public static final MoltaRegistry<ParticleType<?>> PARTICLE_TYPES =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<SimpleParticleType> STEAM_JET =
            PARTICLE_TYPES.register("steam_jet", () -> new SimpleParticleType(false));
    public static final MoltaReg<SimpleParticleType> STEAM_WISP =
            PARTICLE_TYPES.register("steam_wisp", () -> new SimpleParticleType(false));
    public static final MoltaReg<SimpleParticleType> FORGE_SPARK =
            PARTICLE_TYPES.register("forge_spark", () -> new SimpleParticleType(false));
    public static final MoltaReg<SimpleParticleType> MOLTEN_DROP =
            PARTICLE_TYPES.register("molten_drop", () -> new SimpleParticleType(false));
    public static final MoltaReg<SimpleParticleType> PRESSURE_RING =
            PARTICLE_TYPES.register("pressure_ring", () -> new SimpleParticleType(false));
    public static final MoltaReg<SimpleParticleType> EMBER_MOTE =
            PARTICLE_TYPES.register("ember_mote", () -> new SimpleParticleType(false));

    private ModParticles() {
    }

    public static void registerAll(MoltaRegistrar<ParticleType<?>> registrar) {
        PARTICLE_TYPES.registerAll(registrar);
    }
}
