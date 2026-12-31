package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** Somewhere on a map of the world, in pixels of its image. */
public record Spot(double x, double y) {
    public Spot {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new RefusedException(AtlasProblem.SPOT_NOT_VALID);
        }
    }
}
