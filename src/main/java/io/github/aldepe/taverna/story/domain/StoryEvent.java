package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteGone;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.PageGone;
import io.github.aldepe.taverna.story.domain.StoryNews.PageSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.StageSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.TieGone;
import io.github.aldepe.taverna.story.domain.StoryNews.TieSeen;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Something that has changed in a story. It carries what there was before, to tell each person only what is new. */
public sealed interface StoryEvent {

    CampaignId campaign();

    /** Whoever would see the same as before does not even find out that something has changed. */
    Optional<? extends StoryNews> seenBy(Viewer viewer);

    /** Without a before it is new, and without an after it has been deleted. */
    record PageChanged(Optional<OpenPage> before, Optional<OpenPage> after) implements StoryEvent {

        private OpenPage any() {
            return after.or(() -> before).orElseThrow();
        }

        @Override
        public CampaignId campaign() {
            return any().campaign();
        }

        @Override
        public Optional<StoryNews> seenBy(Viewer viewer) {
            var old = before.flatMap(page -> page.seenBy(viewer));
            var now = after.flatMap(page -> page.seenBy(viewer));
            if (now.equals(old)) {
                return Optional.empty();
            }
            return Optional.of(now.<StoryNews>map(page -> seen(old, page)).orElseGet(() -> new PageGone(any().id())));
        }

        private static PageSeen seen(Optional<SeenPage> old, SeenPage now) {
            var known = old.map(SeenPage::pieces).orElse(List.of()).stream()
                    .map(SeenPiece::id)
                    .collect(Collectors.toSet());
            return new PageSeen(
                    now,
                    old.isEmpty(),
                    now.pieces().stream()
                            .map(SeenPiece::id)
                            .filter(id -> !known.contains(id))
                            .collect(Collectors.toSet()));
        }
    }

    /** The DM wants these ones to look at a page that they already knew. For them, it is as if it was new. */
    record PageHeldUp(OpenPage page, Readers to) implements StoryEvent {

        @Override
        public CampaignId campaign() {
            return page.campaign();
        }

        @Override
        public Optional<PageSeen> seenBy(Viewer viewer) {
            return page.seenBy(viewer)
                    .filter(seen -> !viewer.dm() && to.include(viewer.account()))
                    .map(seen -> new PageSeen(seen, true, Set.of()));
        }
    }

    /** There is another scene on the screen, or none, or a session has begun or has ended. */
    record StageChanged(Stage before, Shown shownBefore, Stage after, Shown shown) implements StoryEvent {

        @Override
        public CampaignId campaign() {
            return after.campaign();
        }

        @Override
        public Optional<StageSeen> seenBy(Viewer viewer) {
            return Stream.of(after.seenBy(viewer, shown))
                    .filter(now -> !now.equals(before.seenBy(viewer, shownBefore)))
                    .map(StageSeen::new)
                    .findFirst();
        }
    }

    /** The same as with the notes. */
    record TieChanged(Optional<Tie> before, Optional<Tie> after, Shown shown) implements StoryEvent {

        private Tie any() {
            return after.or(() -> before).orElseThrow();
        }

        @Override
        public CampaignId campaign() {
            return any().campaign();
        }

        @Override
        public Optional<StoryNews> seenBy(Viewer viewer) {
            var old = before.flatMap(tie -> tie.seenBy(viewer, shown));
            var now = after.flatMap(tie -> tie.seenBy(viewer, shown));
            if (now.equals(old)) {
                return Optional.empty();
            }
            return Optional.of(now.<StoryNews>map(TieSeen::new).orElseGet(() -> new TieGone(any().id())));
        }
    }

    /** The same as with the pages: new, changed or deleted. */
    record NoteChanged(Optional<Note> before, Optional<Note> after, Shown shown) implements StoryEvent {

        private Note any() {
            return after.or(() -> before).orElseThrow();
        }

        @Override
        public CampaignId campaign() {
            return any().campaign();
        }

        @Override
        public Optional<StoryNews> seenBy(Viewer viewer) {
            var old = before.flatMap(note -> note.seenBy(viewer, shown));
            var now = after.flatMap(note -> note.seenBy(viewer, shown));
            if (now.equals(old)) {
                return Optional.empty();
            }
            return Optional.of(now.<StoryNews>map(NoteSeen::new).orElseGet(() -> new NoteGone(any().id())));
        }
    }
}
