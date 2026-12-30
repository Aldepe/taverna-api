package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Something that a player has written on their sheet because it is in no book, with what it changes. */
public record OwnTrait(UUID id, String name, String text, List<Change> changes) {

    static final int MAX_TEXT_LENGTH = 8000;
    private static final int MOST_CHANGES = 20;

    public OwnTrait {
        Objects.requireNonNull(id, "id");
        name = Texts.name(name, Belonging.MAX_NAME_LENGTH, HeroProblem.HERO_NOT_VALID);
        text = Texts.paragraphs(text, MAX_TEXT_LENGTH, HeroProblem.TEXT_TOO_LONG);
        changes = List.copyOf(changes);
        if (changes.size() > MOST_CHANGES) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }
}
