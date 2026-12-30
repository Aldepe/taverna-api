package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.UUID;

/** Something of the catalogue: a monster, a spell, a rule... */
public record EntryId(UUID value) {

    public EntryId {
        Objects.requireNonNull(value, "value");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
