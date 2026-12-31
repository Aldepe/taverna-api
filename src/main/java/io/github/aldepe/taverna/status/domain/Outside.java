package io.github.aldepe.taverna.status.domain;

import java.time.Instant;
import java.util.OptionalInt;

/**
 * What happens when somebody comes in from the Internet.
 *
 * @param at when it was tried
 * @param milliseconds what it took to answer, or nothing when it did not
 */
public record Outside(Instant at, OptionalInt milliseconds) {

    public boolean isOpen() {
        return milliseconds.isPresent();
    }
}
