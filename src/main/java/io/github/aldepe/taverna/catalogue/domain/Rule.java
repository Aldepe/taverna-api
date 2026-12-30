package io.github.aldepe.taverna.catalogue.domain;

import java.util.Objects;

/** A piece of the rules. The group says what it is, such as a trap, or in which chapter it was. */
public record Rule(RuleFamily family, String group, String text) implements Sheet {

    public Rule {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(text, "text");
    }

    @Override
    public EntryKind kind() {
        return EntryKind.RULE;
    }

    /** Its name is not always enough: somebody can look for "falling" by "height". */
    @Override
    public Facets facets() {
        return Facets.of(family).withWords(text);
    }
}
