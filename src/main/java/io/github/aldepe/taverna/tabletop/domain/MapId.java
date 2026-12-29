package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;
import java.util.UUID;

public record MapId(UUID value) {

    public MapId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
