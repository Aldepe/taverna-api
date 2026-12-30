package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import java.time.Instant;
import java.util.Optional;

/** A piece of a page, as somebody gets to know it. */
public record SeenPiece(
        PieceId id,
        PieceKind kind,
        String title,
        MarkedText text,
        Optional<PageId> link,
        Optional<ImageId> picture,
        boolean done,
        boolean aside,
        Optional<Instant> since,
        Optional<Backstage> backstage) {

    /** Only for the DM. */
    public record Backstage(String cue, Readers readers, int version) {}
}
