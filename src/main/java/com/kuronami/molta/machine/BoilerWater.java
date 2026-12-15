package com.kuronami.molta.machine;

import com.kuronami.molta.registry.ModFluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Boiler feed-water checks shared by every boiler: plain water works, and
 * preheated condensate works too (and burns fuel 20% slower, see
 * {@code CondensateLoopLogic.effectiveBurnStep}).
 */
public final class BoilerWater {
    private BoilerWater() {
    }

    public static boolean isBoilerWater(FluidStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getFluid() == net.minecraft.world.level.material.Fluids.WATER
                || stack.getFluid() == ModFluids.CONDENSATE_WATER.get();
    }

    public static boolean isCondensate(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ModFluids.CONDENSATE_WATER.get();
    }
}
