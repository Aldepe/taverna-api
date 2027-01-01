package io.github.aldepe.taverna.failures.application;

import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.Trouble;
import io.github.aldepe.taverna.status.Watcher;
import java.time.Instant;
import java.util.Set;

@UseCase
public class WatchFailures implements Watcher {

    private final FailureRepositoryPort failures;

    public WatchFailures(FailureRepositoryPort failures) {
        this.failures = failures;
    }

    @Override
    public Set<Trouble> troubles() {
        return failures.countUnseen() == 0 ? Set.of() : Set.of(Trouble.FAILURES);
    }

    @Override
    public int failuresSince(Instant when) {
        return failures.countSince(when);
    }
}
