package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;

/**
 * The squares or hexagons over a map. The size is the distance between two opposite sides, in pixels of the image, and
 * the start is where one of them has its corner, or its centre when they are hexagons.
 */
public record Grid(GridKind kind, double size, Point start, boolean visible, int feet) {

    private static final double SMALLEST = 8;
    private static final double BIGGEST = 4096;
    private static final int MAX_FEET = 5280;

    public Grid {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(start, "start");
        if (!(size >= SMALLEST && size <= BIGGEST) || feet < 1 || feet > MAX_FEET) {
            throw new RefusedException(TabletopProblem.GRID_NOT_VALID);
        }
    }
}
