package com.kuronami.molta.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** 26.1.2/26.2 shape: source and flowing lava are separate fluids. */
public final class MoltaFluids {
    private MoltaFluids() {
    }

    public static boolean isLava(Fluid fluid) {
        return fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA;
    }

    public static boolean isLavaId(Identifier id) {
        return id.equals(BuiltInRegistries.FLUID.getKey(Fluids.LAVA))
                || id.equals(BuiltInRegistries.FLUID.getKey(Fluids.FLOWING_LAVA));
    }

    public static Fluid sourceOf(FlowingFluid fluid) {
        return fluid.getSource();
    }

    public static Item bucketOf(Fluid fluid) {
        return fluid.getBucket();
    }
}
