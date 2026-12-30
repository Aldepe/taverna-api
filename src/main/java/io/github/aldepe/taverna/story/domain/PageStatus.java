package io.github.aldepe.taverna.story.domain;

import java.util.Optional;

/** How far something has got. What is prepared is a draft, ready or done, and a quest is open, done or failed. */
public enum PageStatus {
    DRAFT,
    READY,
    DONE,
    OPEN,
    FAILED;

    static Optional<PageStatus> atTheBeginningOf(PageKind kind) {
        return switch (kind) {
            case CHAPTER, SCENE, SESSION, ENCOUNTER -> Optional.of(DRAFT);
            case QUEST -> Optional.of(OPEN);
            default -> Optional.empty();
        };
    }

    boolean fits(PageKind kind) {
        return switch (kind) {
            case CHAPTER, SCENE, SESSION, ENCOUNTER -> this == DRAFT || this == READY || this == DONE;
            case QUEST -> this == OPEN || this == DONE || this == FAILED;
            default -> false;
        };
    }
}
