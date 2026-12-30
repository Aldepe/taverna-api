package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Objects;
import java.util.Optional;

/**
 * Something that gives features to a character. The key is where the choices about it begin, and the level is how much of
 * it they have: for a class, the levels in it, and for anything else, all of them. A subclass is of the family of its class.
 */
public record Source(
        String key,
        SourceKind kind,
        String name,
        Optional<EntryId> entry,
        int level,
        Optional<HeroClass> heroClass,
        String family) {

    public enum SourceKind {
        CLASS,
        SUBCLASS,
        SPECIES,
        BACKGROUND,
        FEAT,
        /** What the player has written. */
        OWN
    }

    public Source {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(heroClass, "heroClass");
        Objects.requireNonNull(family, "family");
    }

    /** Anything but a class and its subclass, which go together. */
    static Source of(String key, SourceKind kind, String name, Optional<EntryId> entry, int level) {
        return new Source(key, kind, name, entry, level, Optional.empty(), key);
    }

    static Source ofClass(EntryId id, String name, int level, HeroClass heroClass) {
        return new Source(
                id.toString(), SourceKind.CLASS, name, Optional.of(id), level, Optional.of(heroClass), id.toString());
    }

    Source subclass(EntryId id, String subclass) {
        return new Source(id.toString(), SourceKind.SUBCLASS, subclass, Optional.of(id), level, heroClass, family);
    }
}
