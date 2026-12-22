package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.transfer.MoltaFluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

/**
 * Conversion helpers between Molta's {@link MoltaFluidStack} and Fabric's
 * {@link FluidVariant}, preserving the NBT tag.
 */
public final class FabricFluidConverters {

    private FabricFluidConverters() {
    }

    public static FluidVariant toVariant(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidVariant.blank();
        }
        return FluidVariant.of(stack.getFluid(), stack.getTag());
    }

    public static MoltaFluidStack toMolta(FluidVariant variant, int millibuckets) {
        if (variant == null || variant.isBlank() || millibuckets <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(
                variant.getFluid(),
                millibuckets,
                variant.getNbt());
    }
}
