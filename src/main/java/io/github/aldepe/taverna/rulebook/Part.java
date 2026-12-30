package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.Objects;

/** One of the things that a character is made of, with its name. */
public record Part(EntryId id, String name, HeroOption option) {

    public Part {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(option, "option");
    }
}
