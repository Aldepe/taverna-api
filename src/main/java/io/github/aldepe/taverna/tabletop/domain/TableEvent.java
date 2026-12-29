package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.List;
import java.util.Optional;

/** Something that has happened on a table. */
public sealed interface TableEvent {

    CampaignId campaign();

    /**
     * What this person gets to know about it: the same, something else or nothing. Everything that is kept from the
     * players is kept here and in {@link MapContents#seenBy}.
     */
    Optional<? extends TableEvent> seenBy(Viewer viewer);

    /** There is another map on the table, or none, or the DM has changed who can draw. */
    record TableChanged(GameTable table) implements TableEvent {

        @Override
        public CampaignId campaign() {
            return table.campaign();
        }

        @Override
        public Optional<TableChanged> seenBy(Viewer viewer) {
            return Optional.of(this);
        }
    }

    /** What happens inside a map. */
    sealed interface MapEvent extends TableEvent {

        OpenMap map();

        @Override
        default CampaignId campaign() {
            return map().campaign();
        }
    }

    /** It has another name or another grid. */
    record MapChanged(OpenMap map, long stamp) implements MapEvent {

        @Override
        public Optional<MapChanged> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer));
        }
    }

    /** There is a new token, or one has changed. Without a before, it is new. */
    record TokenChanged(OpenMap map, long stamp, AccountId by, Optional<Token> before, Token token)
            implements MapEvent {

        @Override
        public Optional<MapEvent> seenBy(Viewer viewer) {
            if (!map.visibleTo(viewer)) {
                return Optional.empty();
            }
            if (token.visibleTo(viewer)) {
                return Optional.of(this);
            }
            return before.filter(old -> old.visibleTo(viewer)).map(old -> new TokenGone(map, stamp, by, old));
        }
    }

    record TokenGone(OpenMap map, long stamp, AccountId by, Token token) implements MapEvent {

        @Override
        public Optional<TokenGone> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && token.visibleTo(viewer));
        }
    }

    /** Somebody has it in the hand, and by now it is there. Nothing is saved until they put it down. */
    record TokenHeld(OpenMap map, AccountId by, Token token, Point at) implements MapEvent {

        @Override
        public Optional<TokenHeld> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && token.visibleTo(viewer));
        }
    }

    record TokenLetGo(OpenMap map, Token token) implements MapEvent {

        @Override
        public Optional<TokenLetGo> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && token.visibleTo(viewer));
        }
    }

    record DrawingAdded(OpenMap map, long stamp, Drawing drawing) implements MapEvent {

        @Override
        public Optional<DrawingAdded> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && drawing.visibleTo(viewer));
        }
    }

    record DrawingsErased(OpenMap map, long stamp, List<Drawing> drawings) implements MapEvent {

        public DrawingsErased {
            drawings = List.copyOf(drawings);
        }

        @Override
        public Optional<DrawingsErased> seenBy(Viewer viewer) {
            var seen = drawings.stream()
                    .filter(drawing -> drawing.visibleTo(viewer))
                    .toList();
            return Optional.of(new DrawingsErased(map, stamp, seen))
                    .filter(event -> map.visibleTo(viewer) && !seen.isEmpty());
        }
    }

    /** Somebody wants the others to look there. It is not saved. */
    record PlacePointed(OpenMap map, AccountId by, Point at) implements MapEvent {

        @Override
        public Optional<PlacePointed> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer));
        }
    }
}
