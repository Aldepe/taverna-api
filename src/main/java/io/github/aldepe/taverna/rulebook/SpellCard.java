package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A spell, with what is needed to cast it. The rest is in the catalogue. */
public record SpellCard(
        EntryId id,
        String name,
        int level,
        List<CharacterClass> classes,
        boolean ritual,
        boolean concentration,
        String castingTime,
        String range,
        Optional<SpellDeed> deed) {

    public SpellCard {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(deed, "deed");
        classes = List.copyOf(classes);
    }

    public boolean isCantrip() {
        return level == 0;
    }
}
