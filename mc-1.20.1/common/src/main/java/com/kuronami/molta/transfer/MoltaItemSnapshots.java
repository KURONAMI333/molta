package com.kuronami.molta.transfer;

/**
 * Snapshot/commit composition helpers for {@link MoltaItemHandler} wrappers
 * that delegate to one or more underlying {@link MoltaItemInventory}s or handlers.
 */
public final class MoltaItemSnapshots {

    private MoltaItemSnapshots() {
    }

    public static Object capture(MoltaItemHandler... handlers) {
        Object[] snapshots = new Object[handlers.length];
        for (int i = 0; i < handlers.length; i++) {
            MoltaItemHandler h = handlers[i];
            snapshots[i] = h == null ? null : h.captureSnapshot();
        }
        return snapshots;
    }

    public static void restore(Object snapshot, MoltaItemHandler... handlers) {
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

    public static void commit(MoltaItemHandler... handlers) {
        for (MoltaItemHandler h : handlers) {
            if (h != null) {
                h.onFinalCommit();
            }
        }
    }
}
