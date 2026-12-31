package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.Pulse;
import java.time.Instant;
import java.util.List;

public interface PulseRepositoryPort {

    void add(Pulse pulse);

    /** In the order in which they were taken. */
    List<Pulse> since(Instant when);

    void forgetBefore(Instant when);
}
