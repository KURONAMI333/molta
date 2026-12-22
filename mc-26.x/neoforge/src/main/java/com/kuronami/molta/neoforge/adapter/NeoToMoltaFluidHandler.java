package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.ToIntFunction;

/**
 * Exposes a NeoForge {@link ResourceHandler} of {@link FluidResource} as a
 * {@link MoltaFluidHandler}. Reads are direct; writes open a root transaction
 * (or join the transaction already open on this thread) and commit it only for
 * {@link FluidAction#EXECUTE}.
 */
public class NeoToMoltaFluidHandler implements MoltaFluidHandler {
    protected final ResourceHandler<FluidResource> delegate;

    public NeoToMoltaFluidHandler(ResourceHandler<FluidResource> delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
    }

    public ResourceHandler<FluidResource> getNeoDelegate() {
        return this.delegate;
    }

    @Override
    public int getTanks() {
        return this.delegate.size();
    }

    @Override
    public MoltaFluidStack getFluidInTank(int tank) {
        return NeoFluidConverters.toMolta(FluidUtil.getStack(this.delegate, tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getCapacityAsInt(tank, this.delegate.getResource(tank));
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        return tank >= 0 && tank < this.delegate.size() && !stack.isEmpty()
                && this.delegate.isValid(tank, NeoFluidConverters.toResource(stack));
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) {
            return 0;
        }
        return run(action, transaction -> this.delegate.insert(
                NeoFluidConverters.toResource(resource), resource.getAmount(), transaction));
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        int extracted = run(action, transaction -> this.delegate.extract(
                NeoFluidConverters.toResource(resource), resource.getAmount(), transaction));
        return extracted <= 0 ? MoltaFluidStack.EMPTY : resource.copyWithAmount(extracted);
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        for (int tank = 0; tank < this.delegate.size(); tank++) {
            FluidResource present = this.delegate.getResource(tank);
            if (present.isEmpty() || this.delegate.getAmountAsLong(tank) <= 0) {
                continue;
            }
            final int tankIndex = tank;
            int available = Math.min(maxDrain, this.delegate.getAmountAsInt(tankIndex));
            int extracted = run(action,
                    transaction -> this.delegate.extract(tankIndex, present, available, transaction));
            if (extracted > 0) {
                return NeoFluidConverters.toMolta(present.toStack(extracted));
            }
        }
        return MoltaFluidStack.EMPTY;
    }

    /**
     * Runs {@code operation} inside a transaction and commits it only for
     * EXECUTE. Joins the current transaction when one is already open so that
     * nested transfers stay rollback-consistent.
     */
    protected static int run(FluidAction action, ToIntFunction<TransactionContext> operation) {
        return NeoTransactionRunner.run(action.execute(), operation);
    }
}
