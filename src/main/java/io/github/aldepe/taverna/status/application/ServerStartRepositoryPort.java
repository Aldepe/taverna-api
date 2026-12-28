package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.ServerHistory;
import java.time.Instant;
import java.util.Optional;

public interface ServerStartRepositoryPort {

    void add(Instant startedAt);

    /** Empty until the first start has been saved. */
    Optional<ServerHistory> history();
}
