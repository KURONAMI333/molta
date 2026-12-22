package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Value converters between the clean-room fluid stack/action types and the
 * NeoForge 1.21.1 types. Data component patches are preserved verbatim.
 */
public final class NeoFluidConverters {
    private NeoFluidConverters() {
    }

    public static MoltaFluidStack toMolta(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        return new MoltaFluidStack(stack.getFluidHolder(), stack.getAmount(), stack.getComponentsPatch());
    }

    public static FluidStack toNeo(MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        return new FluidStack(stack.getFluidHolder(), stack.getAmount(), stack.getComponentsPatch());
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
