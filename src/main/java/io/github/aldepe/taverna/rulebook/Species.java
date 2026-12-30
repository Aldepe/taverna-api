package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.Emblem;
import java.util.List;
import java.util.Objects;

/** The people that a character comes from. With several sizes, the player says which. The speed is in metres. */
public record Species(
        Emblem emblem, String creatureType, String size, List<HeroSize> sizes, double speed, List<Trait> traits)
        implements HeroOption {

    public enum HeroSize {
        SMALL,
        MEDIUM
    }

    public Species {
        Objects.requireNonNull(emblem, "emblem");
        Objects.requireNonNull(creatureType, "creatureType");
        Objects.requireNonNull(size, "size");
        sizes = List.copyOf(sizes);
        traits = List.copyOf(traits);
    }
}
