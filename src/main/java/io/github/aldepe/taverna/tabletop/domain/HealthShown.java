package io.github.aldepe.taverna.tabletop.domain;

import java.util.Optional;

/** How much the players get to know about the health of somebody. */
public enum HealthShown {
    NOTHING,
    WORD,
    BAR,
    NUMBERS;

    Optional<HealthSeen> of(Health health) {
        return switch (this) {
            case NOTHING -> Optional.empty();
            case WORD -> Optional.of(new HealthSeen.Word(health.wounds()));
            case BAR -> Optional.of(new HealthSeen.Bar(health.part()));
            case NUMBERS -> Optional.of(new HealthSeen.Numbers(health));
        };
    }
}
