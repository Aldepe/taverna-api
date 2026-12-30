package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * A page, as somebody knows it without opening it. It is what travels, and never the page itself. If it is aside, only
 * some of the players have been shown it.
 */
public record SeenCover(
        PageId id,
        PageKind kind,
        String title,
        Optional<ImageId> picture,
        Focus focus,
        Optional<PageId> parent,
        Optional<PageStatus> status,
        Optional<Weather> weather,
        Optional<LocalDate> heldOn,
        int done,
        int steps,
        boolean aside,
        Optional<Instant> since,
        Optional<EntryId> entry,
        Optional<Emblem> emblem,
        Optional<Backstage> backstage) {

    /** Only for the DM. */
    public record Backstage(
            String playersTitle, List<String> tags, Optional<MapId> map, Readers readers, int version) {}
}
