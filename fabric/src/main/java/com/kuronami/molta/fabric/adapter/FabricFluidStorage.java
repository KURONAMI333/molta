package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * Exposes a {@link MoltaFluidHandler} as a Fabric Transfer API
 * {@link Storage}{@code <FluidVariant>}.
 *
 * <p>Unit conversion uses {@code 1 mB = 81 droplets} ({@link FluidUnits}).
 * Sub-millibucket droplet fractions are floored/rejected rather than rounded up.
 * Snapshot capture/restore delegates directly to {@link MoltaFluidHandler} so
 * aborted transactions leave state untouched and fire zero change notifications,
 * while committed transactions flush notifications once in {@link #onFinalCommit()}.</p>
 */
public final class FabricFluidStorage extends SnapshotParticipant<Object> implements Storage<FluidVariant> {

    private final MoltaFluidHandler delegate;

    public FabricFluidStorage(MoltaFluidHandler delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    public MoltaFluidHandler getMoltaDelegate() {
        return delegate;
    }

    @Override
    protected Object createSnapshot() {
        return delegate.captureSnapshot();
    }

    @Override
    protected void readSnapshot(Object snapshot) {
        delegate.restoreSnapshot(snapshot);
    }

    @Override
    protected void onFinalCommit() {
        delegate.onFinalCommit();
    }

    @Override
    public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0L) {
            return 0L;
        }
        int mb = FluidUnits.dropletsToMbFloor(maxAmount);
        if (mb <= 0) {
            return 0L;
        }
        MoltaFluidStack request = FabricFluidConverters.toMolta(resource, mb);
        int simulated = delegate.fill(request, MoltaFluidHandler.FluidAction.SIMULATE);
        if (simulated <= 0) {
            return 0L;
        }
        updateSnapshots(transaction);
        int filled = delegate.fill(request, MoltaFluidHandler.FluidAction.EXECUTE);
        return FluidUnits.mbToDroplets(filled);
    }

    @Override
    public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource == null || resource.isBlank() || maxAmount <= 0L) {
            return 0L;
        }
        int mb = FluidUnits.dropletsToMbFloor(maxAmount);
        if (mb <= 0) {
            return 0L;
        }
        MoltaFluidStack request = FabricFluidConverters.toMolta(resource, mb);
        MoltaFluidStack simulated = delegate.drain(request, MoltaFluidHandler.FluidAction.SIMULATE);
        if (simulated.isEmpty()) {
            return 0L;
        }
        updateSnapshots(transaction);
        MoltaFluidStack drained = delegate.drain(request, MoltaFluidHandler.FluidAction.EXECUTE);
        return FluidUnits.mbToDroplets(drained.getAmount());
    }

    @Override
    public Iterator<StorageView<FluidVariant>> iterator() {
        int tanks = delegate.getTanks();
        if (tanks <= 0) {
            return Collections.emptyIterator();
        }
        List<StorageView<FluidVariant>> views = new ArrayList<>(tanks);
        for (int i = 0; i < tanks; i++) {
            views.add(new TankView(i));
        }
        return views.iterator();
    }

    private final class TankView implements StorageView<FluidVariant> {
        private final int tank;

        private TankView(int tank) {
            this.tank = tank;
        }

        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            if (resource == null || resource.isBlank() || !resource.equals(getResource())) {
                return 0L;
            }
            return FabricFluidStorage.this.extract(resource, maxAmount, transaction);
        }

        @Override
        public boolean isResourceBlank() {
            return delegate.getFluidInTank(tank).isEmpty();
        }

        @Override
        public FluidVariant getResource() {
            return FabricFluidConverters.toVariant(delegate.getFluidInTank(tank));
        }

        @Override
        public long getAmount() {
            return FluidUnits.mbToDroplets(delegate.getFluidInTank(tank).getAmount());
        }

        @Override
        public long getCapacity() {
            return FluidUnits.mbToDroplets(delegate.getTankCapacity(tank));
        }
    }
}
