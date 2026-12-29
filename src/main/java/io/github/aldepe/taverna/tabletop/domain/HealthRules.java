package io.github.aldepe.taverna.tabletop.domain;

import java.util.Objects;

/** What the players see at a table about the health of the others. A creature can have its own rule. */
public record HealthRules(HealthShown enemies, HealthShown companions) {

    /** Until the DM decides something else. */
    public static final HealthRules USUAL = new HealthRules(HealthShown.WORD, HealthShown.WORD);

    public HealthRules {
        Objects.requireNonNull(enemies, "enemies");
        Objects.requireNonNull(companions, "companions");
    }
}
