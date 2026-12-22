package com.kuronami.molta.forge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Exposes a NeoForge {@link IFluidHandler} as a {@link MoltaFluidHandler}.
 */
public class ForgeToMoltaFluidHandler implements MoltaFluidHandler {
    protected final IFluidHandler delegate;

    public ForgeToMoltaFluidHandler(IFluidHandler delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
    }

    public IFluidHandler getNeoDelegate() {
        return this.delegate;
    }

    @Override
    public int getTanks() {
        return this.delegate.getTanks();
    }

    @Override
    public MoltaFluidStack getFluidInTank(int tank) {
        return ForgeFluidConverters.toMolta(this.delegate.getFluidInTank(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        return this.delegate.isFluidValid(tank, ForgeFluidConverters.toNeo(stack));
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        return this.delegate.fill(ForgeFluidConverters.toNeo(resource), ForgeFluidConverters.toNeo(action));
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        FluidStack drained = this.delegate.drain(ForgeFluidConverters.toNeo(resource), ForgeFluidConverters.toNeo(action));
        return ForgeFluidConverters.toMolta(drained);
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        return ForgeFluidConverters.toMolta(this.delegate.drain(maxDrain, ForgeFluidConverters.toNeo(action)));
    }
}
