package io.github.aldepe.taverna.story.domain;

import java.util.Objects;
import java.util.UUID;

public record TieId(UUID value) {
    public TieId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
