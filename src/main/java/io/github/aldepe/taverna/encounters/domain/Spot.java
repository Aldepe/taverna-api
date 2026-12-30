package io.github.aldepe.taverna.encounters.domain;

import io.github.aldepe.taverna.shared.RefusedException;

/** Where somebody waits on the map: their centre, in pixels of its image. */
public record Spot(double x, double y) {

    public Spot {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new RefusedException(EncounterProblem.ENEMY_NOT_VALID);
        }
    }
}
