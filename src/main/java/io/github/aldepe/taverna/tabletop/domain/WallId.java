package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;
import java.util.UUID;

public record WallId(UUID value) {
    public WallId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
