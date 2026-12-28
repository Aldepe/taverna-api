package io.github.aldepe.taverna.status.domain;

import java.time.Instant;
import java.util.Objects;

/** How many times the server has been started, and when. */
public record ServerHistory(long starts, Instant firstStart, Instant lastStart) {

    public ServerHistory {
        Objects.requireNonNull(firstStart, "firstStart");
        Objects.requireNonNull(lastStart, "lastStart");
        if (starts < 1) {
            throw new IllegalArgumentException("A history needs at least one start");
        }
        if (lastStart.isBefore(firstStart)) {
            throw new IllegalArgumentException("The last start cannot be before the first one");
        }
    }
}
