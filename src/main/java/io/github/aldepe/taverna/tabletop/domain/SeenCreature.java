package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.CreatureId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A creature, as somebody gets to know it. Only whoever can change its numbers has the sheet. */
public record SeenCreature(
        CreatureId id,
        Look look,
        Optional<HealthSeen> health,
        boolean fallen,
        boolean hasSheet,
        List<State> states,
        Optional<Light> light,
        Optional<Sheet> sheet) {

    public SeenCreature {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(look, "look");
        Objects.requireNonNull(health, "health");
        Objects.requireNonNull(light, "light");
        Objects.requireNonNull(sheet, "sheet");
        states = List.copyOf(states);
    }

    public record Sheet(int version, Stats stats, Optional<Secrets> secrets) {}

    /** Only for the DM. */
    public record Secrets(String notes, Optional<HealthShown> shown, Optional<Nature> nature) {}
}
