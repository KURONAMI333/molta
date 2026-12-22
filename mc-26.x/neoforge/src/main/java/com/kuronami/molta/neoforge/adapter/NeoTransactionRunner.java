package com.kuronami.molta.neoforge.adapter;

import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.ToIntFunction;

/**
 * Runs an operation inside the transaction that is already open on this
 * thread, or inside a new root transaction when none is open, committing only
 * when {@code execute} is true. Joining the current transaction keeps nested
 * transfers rollback-consistent instead of failing on a second root.
 */
final class NeoTransactionRunner {

    private NeoTransactionRunner() {
    }

    static int run(boolean execute, ToIntFunction<TransactionContext> operation) {
        TransactionContext current = Transaction.getCurrentOpenedTransaction();
        if (current != null) {
            try (Transaction transaction = Transaction.open(current)) {
                int result = operation.applyAsInt(transaction);
                if (execute) {
                    transaction.commit();
                }
                return result;
            }
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int result = operation.applyAsInt(transaction);
            if (execute) {
                transaction.commit();
            }
            return result;
        }
    }
}
