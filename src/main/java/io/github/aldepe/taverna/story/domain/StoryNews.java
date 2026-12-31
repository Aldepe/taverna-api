package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.PageId;
import java.util.Set;

/** What somebody gets to know about a change. It has already lost whatever is not for them, so all of it can travel. */
public sealed interface StoryNews {

    /** The whole page as it is now for this person. What they had not seen until now is apart, to make something of it. */
    record PageSeen(SeenPage page, boolean isNew, Set<PieceId> newPieces) implements StoryNews {

        public PageSeen {
            newPieces = Set.copyOf(newPieces);
        }
    }

    /** It has been deleted, or it is not for them any more. */
    record PageGone(PageId page) implements StoryNews {}

    record StageSeen(SeenStage stage) implements StoryNews {}

    record NoteSeen(SeenNote note) implements StoryNews {}

    record NoteGone(NoteId note) implements StoryNews {}

    record TieSeen(SeenTie tie) implements StoryNews {}

    record TieGone(TieId tie) implements StoryNews {}
}
