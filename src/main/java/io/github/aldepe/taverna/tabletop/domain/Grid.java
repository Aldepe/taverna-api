package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;

/**
 * The squares or hexagons over a map. The size is the distance between two opposite sides, in pixels of the image, and
 * the start is where one of them has its corner, or its centre when they are hexagons.
 */
public record Grid(GridKind kind, double size, Point start, boolean visible, double metres) {

    private static final double SMALLEST = 8;
    private static final double BIGGEST = 4096;
    private static final double MAX_METRES = 10_000;

    public Grid {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(start, "start");
        if (!(size >= SMALLEST && size <= BIGGEST) || !(metres > 0 && metres <= MAX_METRES)) {
            throw new RefusedException(TabletopProblem.GRID_NOT_VALID);
        }
    }
}
