package io.github.aldepe.taverna.story.domain;

import java.util.Optional;

/** A tie, as somebody knows it. It is aside when the others may not. Only who can change it knows who else sees it. */
public record SeenTie(
        TieId id,
        TieEnd from,
        TieEnd to,
        TieKind kind,
        String words,
        String back,
        boolean aside,
        Optional<Backstage> backstage) {

    public record Backstage(Readers readers, int version) {}
}
