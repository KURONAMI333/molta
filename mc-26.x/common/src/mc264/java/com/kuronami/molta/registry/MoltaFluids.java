package com.kuronami.molta.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** 26.4 shape: one fluid instance covers both source and flowing states. */
public final class MoltaFluids {
    private MoltaFluids() {
    }

    public static boolean isLava(Fluid fluid) {
        return fluid == Fluids.LAVA;
    }

    public static boolean isLavaId(Identifier id) {
        return id.equals(BuiltInRegistries.FLUID.getKey(Fluids.LAVA));
    }

    public static Fluid sourceOf(FlowingFluid fluid) {
        return fluid.getSource().getType();
    }

    public static Item bucketOf(Fluid fluid) {
        return BuiltInRegistries.ITEM.getOptional(fluid.getBucket()).orElse(Items.AIR);
    }
}
