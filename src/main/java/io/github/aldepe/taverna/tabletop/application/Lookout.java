package io.github.aldepe.taverna.tabletop.application;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.CombatChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.DrawingCovered;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.FogChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * Keeps what covers each map. When that changes, nothing happens to the tokens, the drawings and the combat, but some
 * people begin to see them and others lose sight of them, and each one has to find out only about what is theirs.
 */
@Helper
final class Lookout {

    /** On a long walk, they look around this many times. */
    private static final int MOST_LOOKS = 24;

    private final FogRepositoryPort fogs;
    private final WallRepositoryPort walls;
    private final TokenRepositoryPort tokens;
    private final DrawingRepositoryPort drawings;
    private final CombatRepositoryPort combats;
    private final HeldTokens heldTokens;
    private final TableEventsPort events;

    Lookout(
            FogRepositoryPort fogs,
            WallRepositoryPort walls,
            TokenRepositoryPort tokens,
            DrawingRepositoryPort drawings,
            CombatRepositoryPort combats,
            HeldTokens heldTokens,
            TableEventsPort events) {
        this.fogs = fogs;
        this.walls = walls;
        this.tokens = tokens;
        this.drawings = drawings;
        this.combats = combats;
        this.heldTokens = heldTokens;
        this.events = events;
    }

    /** The characters look around again, because one of them, a wall or a light is not how it was. */
    void look(Desk.Turn turn, OpenMap map) {
        change(turn, map, fog -> fog);
    }

    /** One of them has got to where they are by these places. */
    void look(Desk.Turn turn, OpenMap map, Token walker, List<Point> way) {
        fogs.on(map.id()).filter(fog -> fog.eyes().isPresent()).ifPresent(fog -> {
            var inTheWay = walls.on(map.id());
            var seen = someOf(way, map.map().grid().size() / fog.mesh().cell()).stream()
                    .map(place -> fog.seenFrom(place, walker.creature(), map.map(), inTheWay))
                    .reduce(Area.none(fog.mesh()), Area::with);
            replace(turn, map, Optional.of(fog), Optional.of(looked(map, fog, inTheWay, seen)));
        });
    }

    /** One place in each square is enough. */
    private static List<Point> someOf(List<Point> way, double cellsInASquare) {
        var each = Math.max(Math.max(1, (int) cellsInASquare), Math.ceilDiv(way.size(), MOST_LOOKS));
        return IntStream.range(0, way.size())
                .filter(i -> i % each == 0)
                .mapToObj(way::get)
                .toList();
    }

    /** What covers the map is different from now on. Without any fog there is nothing to change. */
    void change(Desk.Turn turn, OpenMap map, UnaryOperator<Fog> how) {
        fogs.on(map.id()).ifPresent(before -> cover(turn, map, how.apply(before)));
    }

    /** There can be some already, or not. The characters look around, if that is how it is opened. */
    void cover(Desk.Turn turn, OpenMap map, Fog fog) {
        var after = fog.eyes().isEmpty() ? fog : looked(map, fog, walls.on(map.id()), Area.none(fog.mesh()));
        replace(turn, map, fogs.on(map.id()), Optional.of(after));
    }

    private Fog looked(OpenMap map, Fog fog, List<Wall> inTheWay, Area onTheWay) {
        return fog.lookedAt(map.map(), tokens.on(map.id()), inTheWay, onTheWay);
    }

    void takeAway(Desk.Turn turn, OpenMap map) {
        replace(turn, map, fogs.on(map.id()), Optional.empty());
    }

    private void replace(Desk.Turn turn, OpenMap map, Optional<Fog> before, Optional<Fog> after) {
        if (before.equals(after)) {
            return;
        }
        var tokensBefore = tokens.on(map.id());
        var drawingsBefore = drawings.on(map.id());
        var combatBefore = combats.on(map.id());
        after.ifPresentOrElse(fog -> fogs.save(map.id(), fog), () -> fogs.delete(map.id()));
        var now = map.under(after);
        heldTokens.changed(now);
        events.publish(new FogChanged(now, turn.stamp(), before, after));
        var rest = new Rest(turn, now);
        rest.tokens(tokensBefore, tokens.on(map.id()));
        rest.drawings(drawingsBefore, drawings.on(map.id()));
        combatBefore.ifPresent(rest::combat);
    }

    /** What is on a map while what covers it changes. */
    private final class Rest {

        private final Desk.Turn turn;
        private final OpenMap map;

        Rest(Desk.Turn turn, OpenMap map) {
            this.turn = turn;
            this.map = map;
        }

        void tokens(List<Token> before, List<Token> after) {
            var now = after.stream().collect(toMap(Token::id, Function.identity()));
            for (var token : before) {
                var same = now.get(token.id());
                if (!same.witnesses().equals(token.witnesses())) {
                    events.publish(new TokenChanged(
                            map,
                            turn.stamp(),
                            turn.viewer().account(),
                            Optional.of(token),
                            same,
                            turn.table().healthRules(),
                            Optional.empty()));
                }
            }
        }

        void drawings(List<Drawing> before, List<Drawing> after) {
            var now = after.stream().collect(toMap(Drawing::id, Function.identity()));
            for (var drawing : before) {
                var same = now.get(drawing.id());
                if (!same.witnesses().equals(drawing.witnesses())) {
                    events.publish(new DrawingCovered(map, turn.stamp(), drawing, same));
                }
            }
        }

        /** Whoever was playing in secret may not be a secret any more. */
        void combat(Combat before) {
            var combat = before;
            for (var token : tokens.on(map.id())) {
                combat = combat.with(token);
            }
            if (!combat.equals(before)) {
                combats.save(combat);
                events.publish(new CombatChanged(map, turn.stamp(), Optional.of(before), Optional.of(combat)));
            }
        }
    }
}
