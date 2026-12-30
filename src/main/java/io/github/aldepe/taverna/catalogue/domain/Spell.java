package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A spell. A cantrip is of level 0. The deed is what is rolled for it, when there is something. */
public record Spell(
        int level,
        SpellSchool school,
        List<CharacterClass> classes,
        String castingTime,
        String range,
        String components,
        String duration,
        boolean ritual,
        boolean concentration,
        String text,
        Optional<SpellDeed> deed)
        implements Sheet {

    private static final int HIGHEST = 9;

    public Spell {
        Objects.requireNonNull(school, "school");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(deed, "deed");
        Objects.checkIndex(level, HIGHEST + 1);
        classes = List.copyOf(classes);
    }

    @Override
    public EntryKind kind() {
        return EntryKind.SPELL;
    }

    @Override
    public Facets facets() {
        return Facets.of(school).withLevel(level).withClasses(classes);
    }
}
