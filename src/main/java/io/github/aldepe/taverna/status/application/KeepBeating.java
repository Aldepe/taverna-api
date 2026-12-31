package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Leaves a sign that the server is still here. When it closes without saying goodbye, that says when it was. */
@UseCase
public class KeepBeating {

    private final ServerStartRepositoryPort starts;
    private final Clock clock;

    public KeepBeating(ServerStartRepositoryPort starts, Clock clock) {
        this.starts = starts;
        this.clock = clock;
    }

    public void stillHere() {
        starts.seen(clock.instant());
    }

    public void goodbye() {
        starts.stopped(clock.instant());
    }
}
