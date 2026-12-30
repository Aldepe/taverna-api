package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;

/** Stands for a creature on a map. The place is the one of its centre. */
public record Token(TokenId id, MapId map, Creature creature, Point at, int rotation, boolean hidden, int version) {

    private static final int FULL_TURN = 360;

    public Token {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(creature, "creature");
        Objects.requireNonNull(at, "at");
        rotation = Math.floorMod(rotation, FULL_TURN);
    }

    public Token movedTo(Point place) {
        return new Token(id, map, creature, place, rotation, hidden, version);
    }

    public Token turnedTo(int degrees) {
        return new Token(id, map, creature, at, degrees, hidden, version);
    }

    public Token hidden(boolean fromNowOn) {
        return new Token(id, map, creature, at, rotation, fromNowOn, version);
    }

    /** The same creature, after something has changed about it. */
    public Token standingFor(Creature changed) {
        return new Token(id, map, changed, at, rotation, hidden, version);
    }

    /** Whoever plays with a hidden token still sees it: it is the others who do not know where it is. */
    public boolean visibleTo(Viewer viewer) {
        return !hidden || obeys(viewer);
    }

    public boolean obeys(Viewer viewer) {
        return viewer.dm() || creature.belongsTo(viewer.account());
    }

    /** Only for whoever can see it. */
    SeenToken seenBy(Viewer viewer, HealthRules rules) {
        return new SeenToken(id, creature.seenBy(viewer, rules), at, rotation, hidden, version);
    }
}
