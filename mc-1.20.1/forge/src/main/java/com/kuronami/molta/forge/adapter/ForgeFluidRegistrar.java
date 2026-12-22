package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaFluidDef;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.function.Consumer;

/**
 * Registers all Molta {@link FluidType}s and {@link ForgeFlowingFluid} pairs on
 * Forge 1.20.1 from the single common {@link MoltaFluidDef} table. Client
 * extensions are attached per FluidType via {@link FluidType#initializeClient}.
 */
public final class ForgeFluidRegistrar {

    private ForgeFluidRegistrar() {
    }

    public static void register(List<MoltaFluidDef> defs, IEventBus modEventBus) {
        DeferredRegister<FluidType> fluidTypes = DeferredRegister.create(
                ForgeRegistries.Keys.FLUID_TYPES, Molta.MODID);
        DeferredRegister<Fluid> fluids = DeferredRegister.create(ForgeRegistries.FLUIDS, Molta.MODID);

        for (MoltaFluidDef def : defs) {
            RegistryObject<FluidType> typeHolder = fluidTypes.register(def.id(), () -> createType(def));
            RegistryObject<ForgeFlowingFluid.Source> sourceHolder = fluids.register(def.id(),
                    () -> new ForgeFlowingFluid.Source(propertiesFor(def, typeHolder)));
            RegistryObject<ForgeFlowingFluid.Flowing> flowingHolder = fluids.register(def.flowingId(),
                    () -> new ForgeFlowingFluid.Flowing(propertiesFor(def, typeHolder)));

            def.source().bindHolder(ForgeRegistryBridge.holder(def.source().id(), sourceHolder), sourceHolder);
            def.flowing().bindHolder(ForgeRegistryBridge.holder(def.flowing().id(), flowingHolder), flowingHolder);
        }

        fluidTypes.register(modEventBus);
        fluids.register(modEventBus);
    }

    private static FluidType createType(MoltaFluidDef def) {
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
        return new FluidType(props) {
            @Override
            public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                consumer.accept(new IClientFluidTypeExtensions() {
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
                });
            }
        };
    }

    private static ForgeFlowingFluid.Properties propertiesFor(MoltaFluidDef def,
            RegistryObject<FluidType> typeHolder) {
        ForgeFlowingFluid.Properties props = new ForgeFlowingFluid.Properties(
                typeHolder, def.source(), def.flowing());
        if (def.blockSupplier() != null) {
            props.block(def.blockSupplier());
        }
        if (def.bucketSupplier() != null) {
            props.bucket(def.bucketSupplier());
        }
        return props;
    }
}
