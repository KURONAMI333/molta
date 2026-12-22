package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Exposes a {@link MoltaFluidHandler} as a NeoForge {@link ResourceHandler} of
 * {@link FluidResource}. Every mutation is recorded in the {@link SnapshotJournal}
 * shared by all adapters of the same delegate (see {@link NeoSharedJournals}) so
 * that an outer transaction can roll the tank back exactly once, and pending
 * change notifications are flushed once the root transaction commits.
 */
public class NeoFluidHandlerAdapter implements ResourceHandler<FluidResource> {
    protected final MoltaFluidHandler delegate;
    private final SnapshotJournal<Object> journal;

    public NeoFluidHandlerAdapter(MoltaFluidHandler delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate must not be null");
        }
        this.delegate = delegate;
        this.journal = NeoSharedJournals.forFluid(delegate);
    }

    public MoltaFluidHandler getMoltaDelegate() {
        return this.delegate;
    }

    @Override
    public int size() {
        return this.delegate.getTanks();
    }

    @Override
    public FluidResource getResource(int index) {
        checkIndex(index);
        return NeoFluidConverters.toResource(this.delegate.getFluidInTank(index));
    }

    @Override
    public long getAmountAsLong(int index) {
        checkIndex(index);
        return this.delegate.getFluidInTank(index).getAmount();
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        checkIndex(index);
        return this.delegate.getTankCapacity(index);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        if (index < 0 || index >= this.delegate.getTanks() || resource.isEmpty()) {
            return false;
        }
        return this.delegate.isFluidValid(index, NeoFluidConverters.toMolta(resource, 1));
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= this.delegate.getTanks() || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        return this.delegate.fill(NeoFluidConverters.toMolta(resource, amount),
                MoltaFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (index < 0 || index >= this.delegate.getTanks() || resource.isEmpty() || amount <= 0) {
            return 0;
        }
        this.journal.updateSnapshots(transaction);
        MoltaFluidStack drained = this.delegate.drain(NeoFluidConverters.toMolta(resource, amount),
                MoltaFluidHandler.FluidAction.EXECUTE);
        return drained.getAmount();
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= this.delegate.getTanks()) {
            throw new IndexOutOfBoundsException("index " + index + " out of bounds for " + this.delegate.getTanks() + " tanks");
        }
    }
}
