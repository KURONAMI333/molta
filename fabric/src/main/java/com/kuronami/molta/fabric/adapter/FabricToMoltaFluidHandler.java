package com.kuronami.molta.fabric.adapter;

import com.kuronami.molta.transfer.FluidUnits;
import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaFluidStack;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Adapts an external Fabric {@link Storage}{@code <FluidVariant>} into Molta's
 * {@link MoltaFluidHandler} boundary.
 */
public final class FabricToMoltaFluidHandler implements MoltaFluidHandler {

    private final Storage<FluidVariant> storage;

    public FabricToMoltaFluidHandler(Storage<FluidVariant> storage) {
        this.storage = Objects.requireNonNull(storage, "storage");
    }

    private List<StorageView<FluidVariant>> views() {
        List<StorageView<FluidVariant>> list = new ArrayList<>();
        for (StorageView<FluidVariant> view : storage) {
            list.add(view);
        }
        return list;
    }

    @Override
    public int getTanks() {
        return views().size();
    }

    @Override
    public MoltaFluidStack getFluidInTank(int tank) {
        List<StorageView<FluidVariant>> list = views();
        if (tank < 0 || tank >= list.size()) {
            return MoltaFluidStack.EMPTY;
        }
        StorageView<FluidVariant> view = list.get(tank);
        if (view.isResourceBlank()) {
            return MoltaFluidStack.EMPTY;
        }
        int mb = FluidUnits.dropletsToMbFloor(view.getAmount());
        return FabricFluidConverters.toMolta(view.getResource(), mb);
    }

    @Override
    public int getTankCapacity(int tank) {
        List<StorageView<FluidVariant>> list = views();
        if (tank < 0 || tank >= list.size()) {
            return 0;
        }
        return FluidUnits.dropletsToMbFloor(list.get(tank).getCapacity());
    }

    @Override
    public boolean isFluidValid(int tank, MoltaFluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long accepted = storage.insert(
                    FabricFluidConverters.toVariant(stack),
                    FluidUnits.mbToDroplets(1),
                    tx);
            return accepted > 0L;
        }
    }

    @Override
    public int fill(MoltaFluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) {
            return 0;
        }
        FluidVariant variant = FabricFluidConverters.toVariant(resource);
        long droplets = FluidUnits.mbToDroplets(resource.getAmount());
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long inserted = storage.insert(variant, droplets, tx);
            int mb = FluidUnits.dropletsToMbFloor(inserted);
            if (mb <= 0) {
                return 0;
            }
            if (action.execute()) {
                // Re-insert exact millibucket multiple if external storage accepted a fractional droplet amount.
                if (inserted % FluidUnits.DROPLETS_PER_MB != 0L) {
                    tx.abort();
                    try (Transaction exactTx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
                        long exact = storage.insert(variant, FluidUnits.mbToDroplets(mb), exactTx);
                        int exactMb = FluidUnits.dropletsToMbFloor(exact);
                        if (exactMb > 0 && exact % FluidUnits.DROPLETS_PER_MB == 0L) {
                            exactTx.commit();
                        }
                        return exactMb;
                    }
                }
                tx.commit();
            }
            return mb;
        }
    }

    @Override
    public MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) {
            return MoltaFluidStack.EMPTY;
        }
        FluidVariant variant = FabricFluidConverters.toVariant(resource);
        long droplets = FluidUnits.mbToDroplets(resource.getAmount());
        try (Transaction tx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            long extracted = storage.extract(variant, droplets, tx);
            int mb = FluidUnits.dropletsToMbFloor(extracted);
            if (mb <= 0) {
                return MoltaFluidStack.EMPTY;
            }
            if (action.execute()) {
                if (extracted % FluidUnits.DROPLETS_PER_MB != 0L) {
                    tx.abort();
                    try (Transaction exactTx = Transaction.openNested(Transaction.getCurrentUnsafe())) {
                        long exact = storage.extract(variant, FluidUnits.mbToDroplets(mb), exactTx);
                        int exactMb = FluidUnits.dropletsToMbFloor(exact);
                        if (exactMb > 0 && exact % FluidUnits.DROPLETS_PER_MB == 0L) {
                            exactTx.commit();
                        }
                        return FabricFluidConverters.toMolta(variant, exactMb);
                    }
                }
                tx.commit();
            }
            return FabricFluidConverters.toMolta(variant, mb);
        }
    }

    @Override
    public MoltaFluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) {
            return MoltaFluidStack.EMPTY;
        }
        FluidVariant target = FluidVariant.blank();
        for (StorageView<FluidVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() >= FluidUnits.DROPLETS_PER_MB) {
                target = view.getResource();
                break;
            }
        }
        if (target.isBlank()) {
            return MoltaFluidStack.EMPTY;
        }
        return drain(FabricFluidConverters.toMolta(target, maxDrain), action);
    }
}
