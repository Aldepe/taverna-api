package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.PageId;
import java.time.Instant;
import java.util.Optional;

/** A note, as somebody gets to read it. If it is about a page that they do not know, it does not say so. */
public record SeenNote(
        NoteId id,
        AccountId author,
        Optional<PageId> page,
        String title,
        MarkedText text,
        boolean shared,
        Optional<AccountId> changedBy,
        Instant changedAt,
        int version) {}
