package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Optional;

/** One of the two things that a tie joins. */
public sealed interface TieEnd {

    record AtPage(PageId page) implements TieEnd {}

    /** The character of somebody. Everybody at the table knows them. */
    record AtCharacter(CreatureId character) implements TieEnd {}

    default Optional<PageId> aPage() {
        return this instanceof AtPage(var page) ? Optional.of(page) : Optional.empty();
    }

    default Optional<CreatureId> aCharacter() {
        return this instanceof AtCharacter(var character) ? Optional.of(character) : Optional.empty();
    }

    default boolean knownTo(Viewer viewer, Shown shown) {
        return aPage().map(page -> shown.to(viewer, page)).orElse(true);
    }
}
