package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import com.kuronami.molta.registry.bridge.MoltaReg;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registers all Molta {@link BaseFlowingFluid}s on NeoForge 26.4 from the
 * single common {@link MoltaFluidDef} table. 26.4 folded FluidType into
 * {@link Fluid.Properties}, so density/temperature/viscosity are no longer
 * registration-time data.
 */
public final class NeoFluidRegistrar {

    private static final Map<Fluid, MoltaFluidDef> DEF_BY_FLUID = new LinkedHashMap<>();
    private static List<MoltaFluidDef> registeredDefs = List.of();

    private NeoFluidRegistrar() {
    }

    public static void register(List<MoltaFluidDef> defs, IEventBus modEventBus) {
        DeferredRegister<Fluid> fluids = DeferredRegister.create(Registries.FLUID, Molta.MODID);

        DEF_BY_FLUID.clear();
        registeredDefs = List.copyOf(defs);

        for (MoltaFluidDef def : defs) {
            Fluid.Properties props = propertiesFor(def);

            DeferredHolder<Fluid, BaseFlowingFluid> sourceHolder = fluids.register(def.id(),
                    () -> new BaseFlowingFluid(props, def.blockSupplier()));
            DeferredHolder<Fluid, BaseFlowingFluid> flowingHolder = fluids.register(def.flowingId(),
                    () -> new BaseFlowingFluid(props, def.blockSupplier()));

            def.source().bindHolder(sourceHolder, sourceHolder);
            def.flowing().bindHolder(flowingHolder, flowingHolder);
        }

        fluids.register(modEventBus);
    }

    private static Fluid.Properties propertiesFor(MoltaFluidDef def) {
        Fluid.Properties props = Fluid.Properties.of()
                .descriptionId(def.descriptionId(Molta.MODID))
                .explosionResistance(100.0F);
        if (def.bucketSupplier() != null) {
            Identifier bucketId = def.bucketSupplier() instanceof MoltaReg<?> reg
                    ? reg.id()
                    : Identifier.fromNamespaceAndPath(Molta.MODID, def.id() + "_bucket");
            props.bucketItem(ResourceKey.create(Registries.ITEM, bucketId));
        }
        if (def.lightLevel() > 0) {
            props.lightEmission(def.lightLevel());
        }
        if (def.hasBucketSounds()) {
            props.sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
        }
        return props;
    }

    /** Looks up the visual definition registered for a Molta fluid, or {@code null}. */
    public static MoltaFluidDef findDef(Fluid fluid) {
        if (fluid == null) {
            return null;
        }
        if (DEF_BY_FLUID.isEmpty() && !registeredDefs.isEmpty()) {
            for (MoltaFluidDef def : registeredDefs) {
                DEF_BY_FLUID.put(def.source().get(), def);
                DEF_BY_FLUID.put(def.flowing().get(), def);
            }
        }
        return DEF_BY_FLUID.get(fluid);
    }

    /** Every registered definition, for client-side model registration. */
    public static List<MoltaFluidDef> registeredDefs() {
        return registeredDefs;
    }
}
