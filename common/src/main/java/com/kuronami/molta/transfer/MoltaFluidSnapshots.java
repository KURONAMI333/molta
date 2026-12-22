package com.kuronami.molta.transfer;

/**
 * Snapshot/commit composition helpers for {@link MoltaFluidHandler} wrappers
 * that delegate to one or more underlying {@link MoltaFluidTank}s or handlers.
 */
public final class MoltaFluidSnapshots {

    private MoltaFluidSnapshots() {
    }

    public static Object capture(MoltaFluidHandler... handlers) {
        Object[] snapshots = new Object[handlers.length];
        for (int i = 0; i < handlers.length; i++) {
            MoltaFluidHandler h = handlers[i];
            snapshots[i] = h == null ? null : h.captureSnapshot();
        }
        return snapshots;
    }

    public static void restore(Object snapshot, MoltaFluidHandler... handlers) {
        if (!(snapshot instanceof Object[] snapshots)) {
            return;
        }
        int len = Math.min(snapshots.length, handlers.length);
        for (int i = 0; i < len; i++) {
            if (handlers[i] != null && snapshots[i] != null) {
                handlers[i].restoreSnapshot(snapshots[i]);
            }
        }
    }

    public static void commit(MoltaFluidHandler... handlers) {
        for (MoltaFluidHandler h : handlers) {
            if (h != null) {
                h.onFinalCommit();
            }
        }
    }
}
