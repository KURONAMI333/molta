package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Exposes a {@link MoltaFluidHandler} as a NeoForge {@link IFluidHandler}.
 */
public class NeoFluidHandlerAdapter implements IFluidHandler {
    protected final MoltaFluidHandler delegate;

    public NeoFluidHandlerAdapter(MoltaFluidHandler delegate) {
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
        return NeoFluidConverters.toNeo(this.delegate.getFluidInTank(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return this.delegate.isFluidValid(tank, NeoFluidConverters.toMolta(stack));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return this.delegate.fill(NeoFluidConverters.toMolta(resource), NeoFluidConverters.toMolta(action));
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        MoltaFluidStack drained = this.delegate.drain(NeoFluidConverters.toMolta(resource),
                NeoFluidConverters.toMolta(action));
        return NeoFluidConverters.toNeo(drained);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return NeoFluidConverters.toNeo(this.delegate.drain(maxDrain, NeoFluidConverters.toMolta(action)));
    }
}
