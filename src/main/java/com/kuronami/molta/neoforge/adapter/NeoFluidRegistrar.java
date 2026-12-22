package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registers all Molta {@link FluidType}s and {@link BaseFlowingFluid} pairs on
 * NeoForge from the single common {@link MoltaFluidDef} table, and provides
 * matching client fluid extensions without duplicating visual metadata.
 */
public final class NeoFluidRegistrar {

    private static final Map<String, DeferredHolder<FluidType, FluidType>> FLUID_TYPE_BY_ID =
            new LinkedHashMap<>();
    private static List<MoltaFluidDef> registeredDefs = List.of();

    private NeoFluidRegistrar() {
    }

    public static void register(List<MoltaFluidDef> defs, IEventBus modEventBus) {
        DeferredRegister<FluidType> fluidTypes = DeferredRegister.create(
                NeoForgeRegistries.Keys.FLUID_TYPES, Molta.MODID);
        DeferredRegister<Fluid> fluids = DeferredRegister.create(Registries.FLUID, Molta.MODID);

        FLUID_TYPE_BY_ID.clear();
        registeredDefs = List.copyOf(defs);

        for (MoltaFluidDef def : defs) {
            DeferredHolder<FluidType, FluidType> typeHolder = fluidTypes.register(def.id(), () -> {
                FluidType.Properties props = FluidType.Properties.create()
                        .descriptionId(def.descriptionId(Molta.MODID))
                        .density(def.density())
                        .temperature(def.temperature())
                        .viscosity(def.viscosity())
                        .canConvertToSource(false);
                if (def.lightLevel() > 0) {
                    props.lightLevel(def.lightLevel());
                }
                if (def.hasBucketSounds()) {
                    props.sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
                }
                return new FluidType(props);
            });
            FLUID_TYPE_BY_ID.put(def.id(), typeHolder);

            DeferredHolder<Fluid, BaseFlowingFluid.Source> sourceHolder = fluids.register(def.id(),
                    () -> new BaseFlowingFluid.Source(propertiesFor(def, typeHolder)));
            DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowingHolder = fluids.register(def.flowingId(),
                    () -> new BaseFlowingFluid.Flowing(propertiesFor(def, typeHolder)));

            def.source().bindHolder(sourceHolder, sourceHolder);
            def.flowing().bindHolder(flowingHolder, flowingHolder);
        }

        fluidTypes.register(modEventBus);
        fluids.register(modEventBus);
    }

    private static BaseFlowingFluid.Properties propertiesFor(MoltaFluidDef def,
            DeferredHolder<FluidType, FluidType> typeHolder) {
        BaseFlowingFluid.Properties props = new BaseFlowingFluid.Properties(
                typeHolder, def.source(), def.flowing());
        if (def.blockSupplier() != null) {
            props.block(def.blockSupplier());
        }
        if (def.bucketSupplier() != null) {
            props.bucket(def.bucketSupplier());
        }
        return props;
    }

    /** Registers client-side {@link IClientFluidTypeExtensions} for every Molta fluid definition. */
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        for (MoltaFluidDef def : registeredDefs) {
            DeferredHolder<FluidType, FluidType> typeHolder = FLUID_TYPE_BY_ID.get(def.id());
            if (typeHolder == null) {
                continue;
            }
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return def.stillTex();
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return def.flowTex();
                }

                @Override
                public int getTintColor() {
                    return def.tintArgb();
                }
            }, typeHolder.get());
        }
    }
}
