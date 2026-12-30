package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.UUID;

public record CreatureId(UUID value) {

    public CreatureId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
