package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;

/**
 * Stands for a creature on a map. The place is the one of its centre, and the witnesses are the ones who see that place,
 * which depends on the fog. They are not saved.
 */
public record Token(
        TokenId id,
        MapId map,
        Creature creature,
        Point at,
        int rotation,
        boolean hidden,
        Witnesses witnesses,
        int version) {

    private static final int FULL_TURN = 360;

    public Token {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(creature, "creature");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(witnesses, "witnesses");
        rotation = Math.floorMod(rotation, FULL_TURN);
    }

    /** Where nothing covers it. */
    public Token(TokenId id, MapId map, Creature creature, Point at, int rotation, boolean hidden, int version) {
        this(id, map, creature, at, rotation, hidden, Witnesses.EVERYBODY, version);
    }

    Token at(Point place, Witnesses whoSeesIt) {
        return new Token(id, map, creature, place, rotation, hidden, whoSeesIt, version);
    }

    public Token turnedTo(int degrees) {
        return new Token(id, map, creature, at, degrees, hidden, witnesses, version);
    }

    public Token hidden(boolean fromNowOn) {
        return new Token(id, map, creature, at, rotation, fromNowOn, witnesses, version);
    }

    /** The same creature, after something has changed about it. */
    public Token standingFor(Creature changed) {
        return new Token(id, map, changed, at, rotation, hidden, witnesses, version);
    }

    /**
     * Whoever plays with a hidden token still sees it: it is the others who do not know where it is. The fog only covers
     * the ones that nobody plays with, because the players always know where their companions are.
     */
    public boolean visibleTo(Viewer viewer) {
        return obeys(viewer) || !hidden && (hasAPlayer() || witnesses.include(viewer.account()));
    }

    /** Some of the players do not know that it is there. */
    public boolean isSecret() {
        return hidden || !hasAPlayer() && !witnesses.everybody();
    }

    public boolean hasAPlayer() {
        return creature.look().owner().isPresent();
    }

    public boolean obeys(Viewer viewer) {
        return viewer.dm() || creature.belongsTo(viewer.account());
    }

    /** Only for whoever can see it. */
    SeenToken seenBy(Viewer viewer, HealthRules rules) {
        return new SeenToken(id, creature.seenBy(viewer, rules), at, rotation, hidden, version);
    }
}
