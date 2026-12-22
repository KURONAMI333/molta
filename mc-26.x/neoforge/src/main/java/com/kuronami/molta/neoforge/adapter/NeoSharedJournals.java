package com.kuronami.molta.neoforge.adapter;

import com.kuronami.molta.transfer.MoltaFluidHandler;
import com.kuronami.molta.transfer.MoltaItemHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One {@link SnapshotJournal} per delegate instance, shared by every adapter
 * wrapping that same delegate. NeoForge closes the journals of a transaction in
 * registration order, so two journals for one delegate would restore stale
 * snapshots on abort (the first restores the initial state, the second restores
 * the state captured after the first one's changes).
 *
 * <p>The journal holds the delegate weakly so cached entries can be reclaimed
 * once nothing else references the delegate; the adapters keep it alive for the
 * duration of every operation.</p>
 */
final class NeoSharedJournals {

    private static final Map<MoltaFluidHandler, Journal<MoltaFluidHandler>> FLUID_JOURNALS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<MoltaItemHandler, Journal<MoltaItemHandler>> ITEM_JOURNALS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private NeoSharedJournals() {
    }

    static Journal<MoltaFluidHandler> forFluid(MoltaFluidHandler delegate) {
        synchronized (FLUID_JOURNALS) {
            return FLUID_JOURNALS.computeIfAbsent(delegate,
                    d -> new Journal<>(d, MoltaFluidHandler::captureSnapshot,
                            MoltaFluidHandler::restoreSnapshot, MoltaFluidHandler::onFinalCommit));
        }
    }

    static Journal<MoltaItemHandler> forItem(MoltaItemHandler delegate) {
        synchronized (ITEM_JOURNALS) {
            return ITEM_JOURNALS.computeIfAbsent(delegate,
                    d -> new Journal<>(d, MoltaItemHandler::captureSnapshot,
                            MoltaItemHandler::restoreSnapshot, MoltaItemHandler::onFinalCommit));
        }
    }

    static final class Journal<T> extends SnapshotJournal<Object> {
        private final WeakReference<T> delegate;
        private final Function<T, Object> snapshotter;
        private final BiConsumer<T, Object> restorer;
        private final Consumer<T> committer;

        private Journal(T delegate, Function<T, Object> snapshotter, BiConsumer<T, Object> restorer,
                Consumer<T> committer) {
            this.delegate = new WeakReference<>(delegate);
            this.snapshotter = snapshotter;
            this.restorer = restorer;
            this.committer = committer;
        }

        @Override
        protected Object createSnapshot() {
            T target = this.delegate.get();
            return target == null ? null : this.snapshotter.apply(target);
        }

        @Override
        protected void revertToSnapshot(Object snapshot) {
            T target = this.delegate.get();
            if (target != null && snapshot != null) {
                this.restorer.accept(target, snapshot);
            }
        }

        @Override
        protected void onRootCommit(Object originalState) {
            T target = this.delegate.get();
            if (target != null) {
                this.committer.accept(target);
            }
        }
    }
}
