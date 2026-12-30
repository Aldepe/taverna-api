package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** One of the ways of being of a class. */
public record Subclass(EntryId ofClass, String text, Optional<Casting> casting, List<Trait> traits)
        implements HeroOption {

    public Subclass {
        Objects.requireNonNull(ofClass, "ofClass");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(casting, "casting");
        traits = List.copyOf(traits);
    }
}
