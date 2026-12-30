package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.PageId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A page, as somebody gets to read it. It goes after another one that they also know, or it is the first one. In a
 * session, the guests are the players who came.
 */
public record SeenPage(SeenCover cover, Optional<PageId> after, List<SeenPiece> pieces, Set<AccountId> guests) {

    public SeenPage {
        pieces = List.copyOf(pieces);
        guests = Set.copyOf(guests);
    }
}
