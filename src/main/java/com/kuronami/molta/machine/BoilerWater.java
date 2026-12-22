package com.kuronami.molta.machine;

import com.kuronami.molta.transfer.MoltaFluidStack;

/**
 * Boiler feed-water check shared by every boiler: plain water.
 */
public final class BoilerWater {
    private BoilerWater() {
    }

    public static boolean isBoilerWater(MoltaFluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getFluid() == net.minecraft.world.level.material.Fluids.WATER;
    }
}
