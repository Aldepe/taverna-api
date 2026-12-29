package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;
import java.util.UUID;

public record BlowId(UUID value) {

    public BlowId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
