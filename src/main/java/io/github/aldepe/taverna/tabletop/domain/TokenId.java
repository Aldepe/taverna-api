package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;
import java.util.UUID;

public record TokenId(UUID value) {

    public TokenId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
