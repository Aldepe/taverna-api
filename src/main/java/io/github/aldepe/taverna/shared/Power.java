package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.Optional;

/**
 * Something that a creature can only do a few times, and when it can do it again. What recharges does it when a die of
 * six gives this number or more.
 */
public record Power(PowerKind kind, String name, Comeback comeback, int times, Optional<Integer> from) {

    public enum PowerKind {
        /** One of the things that are written in its sheet, with that name. */
        FEATURE,
        SPELL,
        /** All of them together. They do not have a name of their own. */
        LEGENDARY_ACTIONS,
        /** Everybody has one, but only some know how to do something with it. */
        REACTION
    }

    public enum Comeback {
        /** When its turn begins. */
        TURN,
        /** When its turn begins, if the die wants. */
        RECHARGE,
        REST,
        DAY
    }

    public Power {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(comeback, "comeback");
        if (times < 1 || (comeback == Comeback.RECHARGE) != from.isPresent()) {
            throw new IllegalArgumentException("It would never come back: " + name);
        }
    }
}
