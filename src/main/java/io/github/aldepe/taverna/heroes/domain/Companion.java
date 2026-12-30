package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Objects;

/** Somebody who goes with a character: their familiar, their horse, a spirit. It is another creature of the table. */
public record Companion(CreatureId id, CreatureId hero, EntryId entry) {

    public Companion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(hero, "hero");
        Objects.requireNonNull(entry, "entry");
    }
}
