package io.github.aldepe.taverna.atlas.domain;

import java.util.Objects;
import java.util.UUID;

public record WorldMapId(UUID value) {
    public WorldMapId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
