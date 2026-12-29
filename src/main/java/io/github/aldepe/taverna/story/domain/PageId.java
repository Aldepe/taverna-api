package io.github.aldepe.taverna.story.domain;

import java.util.Objects;
import java.util.UUID;

public record PageId(UUID value) {

    public PageId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
