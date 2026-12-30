package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Subclass;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** One of the things that a character is made of. */
public record HeroSheet(HeroOption option) implements Sheet {

    public HeroSheet {
        Objects.requireNonNull(option, "option");
    }

    @Override
    public EntryKind kind() {
        return switch (option) {
            case HeroClass it -> EntryKind.CLASS;
            case Subclass it -> EntryKind.SUBCLASS;
            case Species it -> EntryKind.SPECIES;
            case Background it -> EntryKind.BACKGROUND;
            case Feat it -> EntryKind.FEAT;
        };
    }

    /** The subclasses are looked for by their class, and the feats by their category. */
    @Override
    public Facets facets() {
        var category = switch (option) {
            case Subclass subclass -> subclass.ofClass().toString();
            case Feat feat -> feat.category().name();
            default -> "";
        };
        return new Facets(category, Optional.empty(), Optional.empty(), List.of(), "");
    }
}
