package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Exposes a {@link MoltaFluidHandler} as a NeoForge {@link IFluidHandler}.
 */
public class ForgeFluidHandlerAdapter implements IFluidHandler {
    protected final MoltaFluidHandler delegate;

    public ForgeFluidHandlerAdapter(MoltaFluidHandler delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
    }

    public MoltaFluidHandler getMoltaDelegate() {
        return this.delegate;
    }

    @Override
    public int getTanks() {
        return this.delegate.getTanks();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return ForgeFluidConverters.toNeo(this.delegate.getFluidInTank(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return this.delegate.isFluidValid(tank, ForgeFluidConverters.toMolta(stack));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return this.delegate.fill(ForgeFluidConverters.toMolta(resource), ForgeFluidConverters.toMolta(action));
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        MoltaFluidStack drained = this.delegate.drain(ForgeFluidConverters.toMolta(resource),
                ForgeFluidConverters.toMolta(action));
        return ForgeFluidConverters.toNeo(drained);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return ForgeFluidConverters.toNeo(this.delegate.drain(maxDrain, ForgeFluidConverters.toMolta(action)));
    }
}
