package io.github.aldepe.taverna.encounters.domain;

import java.util.Objects;
import java.util.UUID;

public record EnemyId(UUID value) {

    public EnemyId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
