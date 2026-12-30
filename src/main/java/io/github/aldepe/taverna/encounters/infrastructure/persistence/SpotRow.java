package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import io.github.aldepe.taverna.encounters.domain.Spot;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
record SpotRow(
        @Column(nullable = false) double x,
        @Column(nullable = false) double y) {

    static SpotRow of(Spot spot) {
        return new SpotRow(spot.x(), spot.y());
    }

    Spot toSpot() {
        return new Spot(x, y);
    }
}
