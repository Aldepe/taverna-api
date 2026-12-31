package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Objects;

/** How one goes from a place to another one of the same map, with the bends that there are between them. */
public record Route(RouteId id, PageId from, PageId to, List<Spot> bends, Surface surface) {

    public static final int MAX_BENDS = 200;

    public enum Surface {
        LAND,
        SEA
    }

    public Route {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(surface, "surface");
        bends = List.copyOf(bends);
        if (from.equals(to) || bends.size() > MAX_BENDS) {
            throw new RefusedException(AtlasProblem.ROUTE_NOT_VALID);
        }
    }

    public boolean goesBy(PageId place) {
        return from.equals(place) || to.equals(place);
    }
}
