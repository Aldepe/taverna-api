package io.github.aldepe.taverna.rulebook;

import java.util.Objects;
import java.util.Optional;

/** What somebody wears. A shield adds its number to the one of whatever they have on. */
public record Armor(ArmorKind kind, int base, Optional<Integer> mostDexterity, int strength, boolean noisy) {

    public enum ArmorKind {
        LIGHT,
        MEDIUM,
        HEAVY,
        SHIELD
    }

    public Armor {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(mostDexterity, "mostDexterity");
    }

    public boolean isShield() {
        return kind == ArmorKind.SHIELD;
    }

    /** The heavy ones do not care about it at all. */
    public int dexterityOf(int modifier) {
        return mostDexterity.map(most -> Math.min(most, modifier)).orElse(modifier);
    }
}
