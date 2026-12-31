package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterGone;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CharacterSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.CombatSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.FogSeen;
import io.github.aldepe.taverna.tabletop.domain.TableNews.SeenBlow;
import io.github.aldepe.taverna.tabletop.domain.TableNews.TokenSeen;
import java.util.List;
import java.util.Optional;

/** Something that has happened on a table. */
public sealed interface TableEvent {

    CampaignId campaign();

    /**
     * What this person gets to know about it: all of it, a part or nothing. Everything that is kept from the players is
     * kept here and in {@link MapContents#seenBy}.
     */
    Optional<? extends TableNews> seenBy(Viewer viewer);

    /** There is another map on the table, or none, or the DM has changed what is allowed. */
    record TableChanged(GameTable table) implements TableEvent, TableNews {

        @Override
        public CampaignId campaign() {
            return table.campaign();
        }

        @Override
        public Optional<TableChanged> seenBy(Viewer viewer) {
            return Optional.of(this);
        }
    }

    /**
     * Something is different in one of the characters, who are in the campaign also when they are on no map. Without a
     * before it is new, and without an after it is not one of them any more.
     */
    record CharacterChanged(
            CampaignId campaign, long stamp, Optional<Creature> before, Optional<Creature> after, HealthRules rules)
            implements TableEvent {

        @Override
        public Optional<TableNews> seenBy(Viewer viewer) {
            var old = before.map(it -> it.seenBy(viewer, rules));
            var now = after.map(it -> it.seenBy(viewer, rules));
            if (now.equals(old)) {
                return Optional.empty();
            }
            return now.<TableNews>map(it -> new CharacterSeen(stamp, it))
                    .or(() -> old.map(it -> new CharacterGone(stamp, it.id())));
        }
    }

    /** The DM lets the players know more about the health of their companions, or less. */
    record CharacterRulesChanged(
            CampaignId campaign, long stamp, Creature character, HealthRules before, HealthRules rules)
            implements TableEvent {

        @Override
        public Optional<TableNews> seenBy(Viewer viewer) {
            var seen = character.seenBy(viewer, rules);
            return seen.equals(character.seenBy(viewer, before))
                    ? Optional.empty()
                    : Optional.of(new CharacterSeen(stamp, seen));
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
    record MapChanged(OpenMap map, long stamp) implements MapEvent, TableNews {

        @Override
        public Optional<MapChanged> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer));
        }
    }

    /**
     * There is a new token, or something has changed about one or about its creature. Without a before, it is new. If a
     * blow has changed it, here it is.
     */
    record TokenChanged(
            OpenMap map,
            long stamp,
            AccountId by,
            Optional<Token> before,
            Token token,
            HealthRules rules,
            Optional<Blow> blow)
            implements MapEvent {

        /** Whoever would see the same as before does not even find out that something has changed. */
        @Override
        public Optional<TableNews> seenBy(Viewer viewer) {
            if (!map.visibleTo(viewer)) {
                return Optional.empty();
            }
            var old = before.filter(it -> it.visibleTo(viewer));
            if (!token.visibleTo(viewer)) {
                return old.map(it -> new TokenGone(map, stamp, by, it));
            }
            var seen = token.seenBy(viewer, rules);
            var strike = blow.flatMap(it -> seenBy(viewer, it));
            var isTheSame = strike.isEmpty()
                    && old.filter(it -> it.seenBy(viewer, rules).equals(seen)).isPresent();
            return isTheSame ? Optional.empty() : Optional.of(new TokenSeen(map, stamp, by, seen, strike));
        }

        private Optional<SeenBlow> seenBy(Viewer viewer, Blow it) {
            return switch (token.creature().howItIsShownTo(viewer, rules)) {
                case NOTHING -> Optional.empty();
                case WORD, BAR -> Optional.of(new SeenBlow(it.kind(), Optional.empty()));
                case NUMBERS -> Optional.of(new SeenBlow(it.kind(), Optional.of(it.amount())));
            };
        }
    }

    /** Nothing has happened to the token, but now the DM lets the players know more about its health, or less. */
    record HealthRulesChanged(OpenMap map, long stamp, AccountId by, Token token, HealthRules before, HealthRules rules)
            implements MapEvent {

        @Override
        public Optional<TableNews> seenBy(Viewer viewer) {
            if (!map.visibleTo(viewer) || !token.visibleTo(viewer)) {
                return Optional.empty();
            }
            var seen = token.seenBy(viewer, rules);
            return seen.equals(token.seenBy(viewer, before))
                    ? Optional.empty()
                    : Optional.of(new TokenSeen(map, stamp, by, seen, Optional.empty()));
        }
    }

    record TokenGone(OpenMap map, long stamp, AccountId by, Token token) implements MapEvent, TableNews {

        @Override
        public Optional<TokenGone> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && token.visibleTo(viewer));
        }
    }

    /**
     * Somebody has it in the hand, and by now it is there. Nothing is saved until they put it down. Over the fog, nobody
     * sees it go by.
     */
    record TokenHeld(OpenMap map, AccountId by, Token token, Point at) implements MapEvent, TableNews {
        @Override
        public Optional<TokenHeld> seenBy(Viewer viewer) {
            return Optional.of(this)
                    .filter(event -> map.visibleTo(viewer)
                            && token.visibleTo(viewer)
                            && map.place(token, at).visibleTo(viewer));
        }
    }

    record TokenLetGo(OpenMap map, Token token) implements MapEvent, TableNews {

        @Override
        public Optional<TokenLetGo> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && token.visibleTo(viewer));
        }
    }

    /** It has begun, it has ended or something is different in it. */
    record CombatChanged(OpenMap map, long stamp, Optional<Combat> before, Optional<Combat> after) implements MapEvent {

        /** A player gets nothing about what happens among the ones who are hidden. */
        @Override
        public Optional<CombatSeen> seenBy(Viewer viewer) {
            var seen = after.flatMap(combat -> combat.seenBy(viewer));
            return map.visibleTo(viewer) && !seen.equals(before.flatMap(combat -> combat.seenBy(viewer)))
                    ? Optional.of(new CombatSeen(map, stamp, seen))
                    : Optional.empty();
        }
    }

    record DrawingAdded(OpenMap map, long stamp, Drawing drawing) implements MapEvent, TableNews {

        @Override
        public Optional<DrawingAdded> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer) && drawing.visibleTo(viewer));
        }
    }

    record DrawingsErased(OpenMap map, long stamp, List<Drawing> drawings) implements MapEvent, TableNews {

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

    /** Now it covers something else, or something less. Without an after, there is no fog any more. */
    record FogChanged(OpenMap map, long stamp, Optional<Fog> before, Optional<Fog> after) implements MapEvent {
        /** What has been opened only for one of the players is a matter of that player. */
        @Override
        public Optional<FogSeen> seenBy(Viewer viewer) {
            var seen = after.map(fog -> fog.seenBy(viewer));
            return map.visibleTo(viewer) && !seen.equals(before.map(fog -> fog.seenBy(viewer)))
                    ? Optional.of(new FogSeen(map, stamp, seen))
                    : Optional.empty();
        }
    }

    /** Nothing has happened to the drawing, but the fog covers it now, or does not cover it any more. */
    record DrawingCovered(OpenMap map, long stamp, Drawing before, Drawing after) implements MapEvent {
        @Override
        public Optional<TableNews> seenBy(Viewer viewer) {
            var sees = after.visibleTo(viewer);
            if (!map.visibleTo(viewer) || sees == before.visibleTo(viewer)) {
                return Optional.empty();
            }
            return Optional.of(
                    sees ? new DrawingAdded(map, stamp, after) : new DrawingsErased(map, stamp, List.of(after)));
        }
    }

    /** There are new ones, or one of the doors has been opened or closed. The players do not find out. */
    record WallsBuilt(OpenMap map, long stamp, List<Wall> walls) implements MapEvent, TableNews {
        public WallsBuilt {
            walls = List.copyOf(walls);
        }

        @Override
        public Optional<WallsBuilt> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> viewer.dm());
        }
    }

    record WallsGone(OpenMap map, long stamp, List<WallId> walls) implements MapEvent, TableNews {
        public WallsGone {
            walls = List.copyOf(walls);
        }

        @Override
        public Optional<WallsGone> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> viewer.dm());
        }
    }

    /** Somebody wants the others to look there. It is not saved. */
    record PlacePointed(OpenMap map, AccountId by, Point at) implements MapEvent, TableNews {

        @Override
        public Optional<PlacePointed> seenBy(Viewer viewer) {
            return Optional.of(this).filter(event -> map.visibleTo(viewer));
        }
    }
}
