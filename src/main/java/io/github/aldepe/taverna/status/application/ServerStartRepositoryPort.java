package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.Fall;
import io.github.aldepe.taverna.status.domain.ServerHistory;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ServerStartRepositoryPort {

    void add(Instant startedAt);

    /** Empty until the first start has been saved. */
    Optional<ServerHistory> history();

    /** The last start is still working at this moment. */
    void seen(Instant when);

    /** And it ends well. */
    void stopped(Instant when);

    /** The ones that ended without saying goodbye, the newest first. */
    List<Fall> fallsSince(Instant when);
}
