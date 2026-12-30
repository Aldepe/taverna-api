package io.github.aldepe.taverna.rulebook;

import java.util.Objects;
import java.util.Set;

/**
 * Something to attack with. The damage is dice, or only a number, and its type is a word. With two hands, some of them
 * do more. The mastery is what those who know it well can do with it, also in words.
 */
public record Weapon(
        boolean martial,
        boolean ranged,
        String damage,
        String type,
        Set<Property> properties,
        String withTwoHands,
        String range,
        String mastery) {

    public enum Property {
        AMMUNITION,
        FINESSE,
        HEAVY,
        LIGHT,
        LOADING,
        REACH,
        THROWN,
        TWO_HANDED,
        VERSATILE
    }

    public Weapon {
        Objects.requireNonNull(damage, "damage");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(withTwoHands, "withTwoHands");
        Objects.requireNonNull(range, "range");
        Objects.requireNonNull(mastery, "mastery");
        properties = Set.copyOf(properties);
    }

    public boolean is(Property property) {
        return properties.contains(property);
    }
}
