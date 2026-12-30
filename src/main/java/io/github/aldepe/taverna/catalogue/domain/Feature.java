package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;

/** Something that a monster is or can do. The text has a few marks of Markdown. */
public record Feature(String name, Optional<Uses> uses, String text) {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_TEXT_LENGTH = 4000;

    public Feature {
        Objects.requireNonNull(uses, "uses");
        name = Texts.name(name, MAX_NAME_LENGTH, CatalogueProblem.MONSTER_NOT_VALID);
        text = Texts.paragraphs(text, MAX_TEXT_LENGTH, CatalogueProblem.TEXT_TOO_LONG);
    }
}
