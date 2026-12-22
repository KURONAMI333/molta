package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributeHandler;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registers all 28 Molta fluid pairs (56 {@link Fluid} entries) and their
 * {@link FluidVariantAttributeHandler} metadata on Fabric 26.3.
 */
public final class FabricFluidRegistrar {

    private static List<MoltaFluidDef> registeredDefs = List.of();
    private static final Map<Fluid, MoltaFluidDef> DEF_BY_FLUID = new LinkedHashMap<>();

    private FabricFluidRegistrar() {
    }

    public static void register(List<MoltaFluidDef> defs) {
        registeredDefs = List.copyOf(defs);
        DEF_BY_FLUID.clear();
        for (MoltaFluidDef def : defs) {
            MoltaFlowingFluid.Source source = new MoltaFlowingFluid.Source(def);
            MoltaFlowingFluid.Flowing flowing = new MoltaFlowingFluid.Flowing(def);

            Identifier sourceId = Identifier.fromNamespaceAndPath(Molta.MODID, def.id());
            Identifier flowingId = Identifier.fromNamespaceAndPath(Molta.MODID, def.flowingId());

            Holder.Reference<Fluid> sourceHolder = Registry.registerForHolder(
                    BuiltInRegistries.FLUID, sourceId, source);
            Holder.Reference<Fluid> flowingHolder = Registry.registerForHolder(
                    BuiltInRegistries.FLUID, flowingId, flowing);

            def.source().bindHolder(sourceHolder, () -> source);
            def.flowing().bindHolder(flowingHolder, () -> flowing);

            DEF_BY_FLUID.put(source, def);
            DEF_BY_FLUID.put(flowing, def);

            FluidVariantAttributeHandler attributes = new MoltaFluidAttributeHandler(def);
            FluidVariantAttributes.register(source, attributes);
            FluidVariantAttributes.register(flowing, attributes);
        }
    }

    public static List<MoltaFluidDef> registeredDefs() {
        return registeredDefs;
    }

    @Nullable
    public static MoltaFluidDef findDef(Fluid fluid) {
        return DEF_BY_FLUID.get(fluid);
    }

    private static final class MoltaFluidAttributeHandler implements FluidVariantAttributeHandler {
        private final MoltaFluidDef def;
        private final Component displayName;

        private MoltaFluidAttributeHandler(MoltaFluidDef def) {
            this.def = def;
            this.displayName = Component.translatable(def.descriptionId(Molta.MODID));
        }

        @Override
        public Component getName(FluidVariant fluidVariant) {
            return displayName;
        }

        @Override
        public Optional<SoundEvent> getFillSound(FluidVariant variant) {
            return def.hasBucketSounds() ? Optional.of(SoundEvents.BUCKET_FILL) : Optional.empty();
        }

        @Override
        public Optional<SoundEvent> getEmptySound(FluidVariant variant) {
            return def.hasBucketSounds() ? Optional.of(SoundEvents.BUCKET_EMPTY) : Optional.empty();
        }

        @Override
        public int getLightEmission(FluidVariant variant) {
            return def.lightLevel();
        }

        @Override
        public int getTemperature(FluidVariant variant) {
            return def.temperature();
        }

        @Override
        public int getViscosity(FluidVariant variant, @Nullable Level world) {
            return def.viscosity();
        }

        @Override
        public boolean isLighterThanAir(FluidVariant variant) {
            return def.isLighterThanAir();
        }
    }
}
