package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** A place on a map, in pixels of its image. */
public record Point(double x, double y) {

    public Point {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new RefusedException(TabletopProblem.PLACE_NOT_VALID);
        }
    }
}
