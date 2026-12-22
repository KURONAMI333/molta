package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Value converters between the clean-room fluid stack types and the
 * NeoForge 26.x resource types. Data component patches are preserved verbatim.
 */
public final class NeoFluidConverters {
    private NeoFluidConverters() {
    }

    public static MoltaFluidStack toMolta(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(stack.typeHolder(), stack.getAmount(), stack.getComponentsPatch());
    }

    public static MoltaFluidStack toMolta(FluidResource resource, int amount) {
        if (resource == null || resource.isEmpty() || amount <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(resource.typeHolder(), amount, resource.getComponentsPatch());
    }

    public static FluidStack toNeo(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        return new FluidStack(stack.getFluidHolder(), stack.getAmount(), stack.getComponentsPatch());
    }

    public static FluidResource toResource(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidResource.EMPTY;
        }
        return FluidResource.of(stack.getFluidHolder(), stack.getComponentsPatch());
    }
}
