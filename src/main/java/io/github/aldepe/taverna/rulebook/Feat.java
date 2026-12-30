package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.Emblem;
import java.util.List;
import java.util.Objects;

public record Feat(
        Emblem emblem,
        FeatCategory category,
        String requirements,
        boolean repeatable,
        String text,
        List<Change> changes,
        List<Choice> choices)
        implements HeroOption {

    public Feat {
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(requirements, "requirements");
        Objects.requireNonNull(text, "text");
        changes = List.copyOf(changes);
        choices = List.copyOf(choices);
    }

    /** All of it is only one. Its name is the one of the feat. */
    @Override
    public List<Trait> traits() {
        return List.of(new Trait("dote", "", 1, text, changes, choices));
    }
}
