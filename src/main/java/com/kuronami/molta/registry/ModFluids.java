package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The {@code molta:steam} fluid. It exists only inside handlers and buckets:
 * no liquid block is registered, so it can never be placed in the world.
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.FLUID_TYPES, Molta.MODID);
    public static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, Molta.MODID);

    public static final DeferredHolder<FluidType, FluidType> STEAM_TYPE = FLUID_TYPES.register("steam",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Molta.MODID + ".steam")
                    .density(-800)
                    .temperature(420)
                    .viscosity(400)
                    .canConvertToSource(false)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> STEAM =
            FLUIDS.register("steam", () -> new BaseFlowingFluid.Source(steamProperties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> STEAM_FLOWING =
            FLUIDS.register("steam_flowing", () -> new BaseFlowingFluid.Flowing(steamProperties()));

    private ModFluids() {
    }

    private static BaseFlowingFluid.Properties steamProperties() {
        // No block(...) on purpose: steam is never placed as a world fluid block.
        return new BaseFlowingFluid.Properties(STEAM_TYPE, STEAM, STEAM_FLOWING)
                .bucket(() -> ModItems.STEAM_BUCKET.get());
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }
}
