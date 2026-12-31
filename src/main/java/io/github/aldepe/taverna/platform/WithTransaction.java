package io.github.aldepe.taverna.platform;

import java.util.function.Supplier;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** For what is not in the database but has to end like it, such as a file that is saved or deleted with its row. */
public final class WithTransaction {

    private WithTransaction() {}

    /** Without a transaction there is nothing to wait for. */
    public static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /** The same thing for everybody who asks for it in this transaction. Without one, each time it is another. */
    public static <T> T shared(Class<T> what, Supplier<T> first) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return first.get();
        }
        if (TransactionSynchronizationManager.getResource(what) instanceof Object known) {
            return what.cast(known);
        }
        var shared = first.get();
        TransactionSynchronizationManager.bindResource(what, shared);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** Another transaction begins in the middle of this one, and it does not know what this one does. */
            @Override
            public void suspend() {
                TransactionSynchronizationManager.unbindResource(what);
            }

            @Override
            public void resume() {
                TransactionSynchronizationManager.bindResource(what, shared);
            }

            @Override
            public void afterCompletion(int status) {
                TransactionSynchronizationManager.unbindResourceIfPossible(what);
            }
        });
        return shared;
    }

    public static void ifItFails(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        action.run();
                    }
                }
            });
        }
    }
}
