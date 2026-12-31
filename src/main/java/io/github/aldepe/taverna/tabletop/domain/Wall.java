package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;

/**
 * Where nobody can see through or walk through. A door is a wall that can be open. The image already shows them to the
 * players, so only the DM knows where these are.
 */
public record Wall(WallId id, MapId map, Point from, Point to, Kind kind, boolean open) {

    public enum Kind {
        WALL,
        DOOR
    }

    public Wall {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(kind, "kind");
        if (from.equals(to) || kind == Kind.WALL && open) {
            throw new RefusedException(TabletopProblem.WALL_NOT_VALID);
        }
    }

    public Wall opened(boolean now) {
        return new Wall(id, map, from, to, kind, now);
    }
}
