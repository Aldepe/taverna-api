package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Objects;
import java.util.Optional;

/**
 * What a page is about, when it is something of the catalogue: a spell, a thing, a monster, or how somebody fights. If its
 * entry is deleted, the page goes on with its drawing.
 */
public record Subject(Optional<EntryId> entry, Optional<Emblem> emblem) {

    public Subject {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(emblem, "emblem");
    }
}
