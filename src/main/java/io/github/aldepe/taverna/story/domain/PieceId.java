package io.github.aldepe.taverna.story.domain;

import java.util.Objects;
import java.util.UUID;

public record PieceId(UUID value) {

    public PieceId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
