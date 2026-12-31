package io.github.aldepe.taverna.tabletop.domain;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * What covers a map. The DM opens it by hand, for everybody or only for one of the players, and what is open is always
 * in sight. If it has eyes, the characters also open what they see from where they are.
 */
public record Fog(Area open, Map<AccountId, Area> asides, Optional<Eyes> eyes) {

    /**
     * What some of the characters have in front of them now, and everything that any of them has ever had. In the dark,
     * each one only sees as far as they can.
     */
    public record Eyes(boolean dark, Area now, Area known) {
        public Eyes {
            Objects.requireNonNull(now, "now");
            Objects.requireNonNull(known, "known");
        }
    }

    /** How much of a wall is seen from a side, in squares. */
    private static final double INTO_THE_WALL = 0.2;

    public Fog {
        Objects.requireNonNull(open, "open");
        Objects.requireNonNull(eyes, "eyes");
        asides = asides.entrySet().stream()
                .filter(aside -> !aside.getValue().isEmpty())
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** At the beginning it covers everything. */
    public static Fog over(Mesh mesh) {
        return new Fog(Area.none(mesh), Map.of(), Optional.empty());
    }

    public Mesh mesh() {
        return open.mesh();
    }

    /** Who sees what happens there now. */
    public Witnesses at(Point place) {
        if (has(open, place) || eyes.filter(it -> has(it.now(), place)).isPresent()) {
            return Witnesses.EVERYBODY;
        }
        return Witnesses.only(asides.entrySet().stream()
                .filter(aside -> has(aside.getValue(), place))
                .map(Map.Entry::getKey)
                .collect(toSet()));
    }

    /** Who knows all these places, although they may not have them in front of them now. */
    public Witnesses whoKnows(List<Point> places) {
        var group = eyes.map(it -> open.with(it.known())).orElse(open);
        if (places.stream().allMatch(place -> has(group, place))) {
            return Witnesses.EVERYBODY;
        }
        return Witnesses.only(asides.entrySet().stream()
                .filter(aside -> places.stream().allMatch(place -> has(group, place) || has(aside.getValue(), place)))
                .map(Map.Entry::getKey)
                .collect(toSet()));
    }

    private static boolean has(Area area, Point place) {
        return area.has(place.x(), place.y());
    }

    /** Everything that a player can have on their screen. Nothing else of the image is given to them. */
    public Area shownTo(AccountId player) {
        return eyes.map(it -> clearFor(player).with(it.known())).orElseGet(() -> clearFor(player));
    }

    /** What they see now, and not only remember. */
    private Area clearFor(AccountId player) {
        var clear = eyes.map(it -> open.with(it.now())).orElse(open);
        return Optional.ofNullable(asides.get(player)).map(clear::with).orElse(clear);
    }

    public Fog opened(Area more, Optional<AccountId> only) {
        return only.map(player -> withAside(player, before -> before.with(more)))
                .orElseGet(() -> new Fog(open.with(more), asides, eyes));
    }

    /**
     * What is covered for everybody is covered for each of them too, and they forget that they had been there. But not
     * what a character is seeing now.
     */
    public Fog closed(Area less, Optional<AccountId> only) {
        return only.map(player -> withAside(player, before -> before.without(less)))
                .orElseGet(() -> new Fog(
                        open.without(less),
                        asides.entrySet().stream()
                                .collect(toMap(
                                        Map.Entry::getKey,
                                        aside -> aside.getValue().without(less))),
                        eyes.map(it -> new Eyes(
                                it.dark(), it.now(), it.known().without(less).with(it.now())))));
    }

    private Fog withAside(AccountId player, UnaryOperator<Area> how) {
        var changed = new HashMap<>(asides);
        changed.put(player, how.apply(asides.getOrDefault(player, Area.none(mesh()))));
        return new Fog(open, changed, eyes);
    }

    /** Whether the characters open it as they go, and whether it is dark. What they already knew, they still do. */
    public Fog withEyes(boolean wanted, boolean dark) {
        if (!wanted) {
            // What they had discovered stays open. Otherwise, everything would be covered again at once.
            return new Fog(eyes.map(it -> open.with(it.known())).orElse(open), asides, Optional.empty());
        }
        var nothing = Area.none(mesh());
        return new Fog(
                open,
                asides,
                Optional.of(eyes.map(it -> new Eyes(dark, it.now(), it.known()))
                        .orElseGet(() -> new Eyes(dark, nothing, nothing))));
    }

    /**
     * The characters look around from where they are. What the last one who has moved has seen on the way here is not in
     * front of them any more, but they know it.
     */
    public Fog lookedAt(BattleMap map, List<Token> tokens, List<Wall> walls, Area onTheWay) {
        return new Fog(open, asides, eyes.map(it -> {
            var now = tokens.stream()
                    .filter(Token::hasAPlayer)
                    .map(token -> seenFrom(token.at(), token.creature(), map, walls))
                    .reduce(Area.none(mesh()), Area::with);
            return new Eyes(it.dark(), now, it.known().with(now).with(onTheWay));
        }));
    }

    /** What a creature sees, or would see, from a place. With light, only the walls stop it. */
    public Area seenFrom(Point place, Creature creature, BattleMap map, List<Wall> walls) {
        var square = map.grid().size();
        var isDark = eyes.filter(Eyes::dark).isPresent();
        var inTheDark = creature.sightInTheDark() * square / map.grid().metres();
        // Even in the dark, everybody knows what they can touch.
        var reach = isDark ? Math.max(square, inTheDark) : Math.hypot(map.width(), map.height());
        return Sight.from(place, reach, square * INTO_THE_WALL, walls, mesh());
    }

    /**
     * How a player gets to a place by where they have been or can see, with some of the places where they go by. Nothing
     * when there is no way.
     */
    public Optional<List<Point>> wayOf(AccountId player, Point from, Point to, List<Wall> walls) {
        return Walk.between(from, to, shownTo(player), walls);
    }

    /** The same for the DM, who can also take somebody to where nobody has been. */
    public Optional<List<Point>> wayOfDm(Token token, Point to, BattleMap map, List<Wall> walls) {
        var known = eyes.map(Eyes::known).orElse(open).with(open).with(seenFrom(to, token.creature(), map, walls));
        return Walk.between(token.at(), to, known, walls);
    }

    /** The DM gets to know all of it, with what everybody sees as what is clear. */
    SeenFog seenBy(Viewer viewer) {
        var clear = viewer.dm() ? eyes.map(it -> open.with(it.now())).orElse(open) : clearFor(viewer.account());
        return new SeenFog(
                clear,
                eyes.map(it -> it.known().without(clear)).orElseGet(() -> Area.none(mesh())),
                Optional.of(this).filter(it -> viewer.dm()));
    }
}
