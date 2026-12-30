package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Reckoning.ClassLevels;
import io.github.aldepe.taverna.shared.CreatureId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A character, as somebody gets to know it. Only some have the whole sheet. */
public record SeenHero(CreatureId id, int level, List<ClassLevels> classes, Optional<OpenHero> whole) {

    public SeenHero {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(whole, "whole");
        classes = List.copyOf(classes);
    }
}
