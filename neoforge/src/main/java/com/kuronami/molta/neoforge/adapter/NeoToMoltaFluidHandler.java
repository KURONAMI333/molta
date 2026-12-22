package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Exposes a NeoForge {@link IFluidHandler} as a {@link MoltaFluidHandler}.
 */
public class NeoToMoltaFluidHandler implements MoltaFluidHandler {
    protected final IFluidHandler delegate;

    public NeoToMoltaFluidHandler(IFluidHandler delegate) {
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
        return NeoFluidConverters.toMolta(this.delegate.getFluidInTank(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        return this.delegate.isFluidValid(tank, NeoFluidConverters.toNeo(stack));
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        return this.delegate.fill(NeoFluidConverters.toNeo(resource), NeoFluidConverters.toNeo(action));
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        FluidStack drained = this.delegate.drain(NeoFluidConverters.toNeo(resource), NeoFluidConverters.toNeo(action));
        return NeoFluidConverters.toMolta(drained);
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        return NeoFluidConverters.toMolta(this.delegate.drain(maxDrain, NeoFluidConverters.toNeo(action)));
    }
}
