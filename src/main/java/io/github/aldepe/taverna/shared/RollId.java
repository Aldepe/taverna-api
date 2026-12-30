package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.UUID;

/** Something that somebody has rolled. If it hurts, the blow is known by the same one. */
public record RollId(UUID value) {

    public RollId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
