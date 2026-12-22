package com.kuronami.molta.transfer;

import org.jetbrains.annotations.Nullable;

/**
 * Clean-room replacement for the fluid handler boundary. The API shape mirrors
 * the 1.21.1 NeoForge fluid handler contract so callers can switch by import
 * alone, while adding transaction snapshot hooks for rollback-safe transfers.
 */
public interface MoltaFluidHandler {
    enum FluidAction {
        EXECUTE, SIMULATE;

        public boolean execute() {
            return this == EXECUTE;
        }

        public boolean simulate() {
            return this == SIMULATE;
        }
    }

    int getTanks();

    MoltaFluidStack getFluidInTank(int tank);

    int getTankCapacity(int tank);

    boolean isFluidValid(int tank, MoltaFluidStack stack);

    int fill(MoltaFluidStack resource, FluidAction action);

    MoltaFluidStack drain(MoltaFluidStack resource, FluidAction action);

    MoltaFluidStack drain(int maxDrain, FluidAction action);

    /**
     * Captures every piece of state this handler mutates during a transfer.
     * The default implementation deep-copies this handler's own tanks; custom
     * handlers with shared pools or flow counters must override and include
     * that shared state too.
     */
    default Object captureSnapshot() {
        int tanks = getTanks();
        MoltaFluidStack[] copy = new MoltaFluidStack[tanks];
        for (int i = 0; i < tanks; i++) {
            copy[i] = getFluidInTank(i).copy();
        }
        return copy;
    }

    /**
     * Restores the handler to a previously captured snapshot without firing
     * any change notifications. Handlers with internal state must override
     * this to write directly instead of going through fill/drain.
     */
    default void restoreSnapshot(Object snapshot) {
        if (this instanceof MoltaFluidTank tank && snapshot instanceof MoltaFluidStack[] tanks && tanks.length > 0) {
            tank.setFluidWithoutNotification(tanks[0]);
        }
    }

    /**
     * Called once when a transaction commits. Pending change notifications
     * accumulated while the transaction was active are flushed here.
     */
    default void onFinalCommit() {
    }
}
