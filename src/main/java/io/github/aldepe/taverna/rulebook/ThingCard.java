package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.Objects;
import java.util.Optional;

/** Something to carry. The weight is in kilos. Some of the magic ones only work for whoever attunes to them. */
public record ThingCard(
        EntryId id, String name, double weight, Optional<Weapon> weapon, Optional<Armor> armor, boolean attunement) {

    public ThingCard {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(weapon, "weapon");
        Objects.requireNonNull(armor, "armor");
    }
}
