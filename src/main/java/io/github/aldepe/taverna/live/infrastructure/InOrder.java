package io.github.aldepe.taverna.live.infrastructure;

import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Does things when the transaction has ended well, in the order in which the transactions end.
 *
 * <p>Waiting for the end is not enough. Between saving a change and telling it, another change can be saved and told
 * first. So a transaction takes its turn just before it ends and keeps it until it has told everything. It does it as
 * late as possible, when it has everything it needs from the database: whoever has the turn never waits for anybody.
 */
@Component
class InOrder {

    private static final Logger LOG = LoggerFactory.getLogger(InOrder.class);

    private final Semaphore turn = new Semaphore(1, true);
    private final EntityManager entities;

    InOrder(EntityManager entities) {
        this.entities = entities;
    }

    void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            turn.acquireUninterruptibly();
            try {
                run(action);
            } finally {
                turn.release();
            }
            return;
        }
        TransactionSynchronizationManager.getSynchronizations().stream()
                .filter(Pending.class::isInstance)
                .map(Pending.class::cast)
                .findFirst()
                .orElseGet(this::newPending)
                .actions
                .add(action);
    }

    private Pending newPending() {
        var pending = new Pending();
        TransactionSynchronizationManager.registerSynchronization(pending);
        return pending;
    }

    private static void run(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            // What had to be saved is saved. Whoever has not heard about it will ask for everything again.
            LOG.error("A change could not be told", error);
        }
    }

    private final class Pending implements TransactionSynchronization {

        private final List<Runnable> actions = new ArrayList<>();
        private boolean hasTheTurn;

        @Override
        public void beforeCommit(boolean readOnly) {
            entities.flush();
            turn.acquireUninterruptibly();
            hasTheTurn = true;
        }

        @Override
        public void afterCommit() {
            actions.forEach(InOrder::run);
        }

        @Override
        public void afterCompletion(int status) {
            if (hasTheTurn) {
                turn.release();
            }
        }
    }
}
