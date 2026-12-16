package com.kuronami.molta.machine;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Boiler feed-water check shared by every boiler: plain water.
 */
public final class BoilerWater {
    private BoilerWater() {
    }

    public static boolean isBoilerWater(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getFluid() == net.minecraft.world.level.material.Fluids.WATER;
    }
}
