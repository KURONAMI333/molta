package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Value converters between the clean-room fluid stack/action types and the
 * Forge 1.20.1 types. NBT tags are preserved verbatim.
 */
public final class ForgeFluidConverters {
    private ForgeFluidConverters() {
    }

    public static MoltaFluidStack toMolta(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(stack.getFluid(), stack.getAmount(), stack.getTag());
    }

    public static FluidStack toNeo(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        return new FluidStack(stack.getFluid(), stack.getAmount(), stack.getTag());
    }

    public static MoltaFluidHandler.FluidAction toMolta(IFluidHandler.FluidAction action) {
        return action != null && action.execute()
                ? MoltaFluidHandler.FluidAction.EXECUTE
                : MoltaFluidHandler.FluidAction.SIMULATE;
    }

    public static IFluidHandler.FluidAction toNeo(MoltaFluidHandler.FluidAction action) {
        return action != null && action.execute()
                ? IFluidHandler.FluidAction.EXECUTE
                : IFluidHandler.FluidAction.SIMULATE;
    }
}
