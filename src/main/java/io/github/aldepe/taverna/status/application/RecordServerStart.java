package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

@UseCase
public class RecordServerStart {

    private final ServerStartRepositoryPort starts;
    private final Clock clock;

    public RecordServerStart(ServerStartRepositoryPort starts, Clock clock) {
        this.starts = starts;
        this.clock = clock;
    }

    public void execute() {
        starts.add(clock.instant());
    }
}
