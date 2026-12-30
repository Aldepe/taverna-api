package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;

/**
 * The numbers of a creature that do not change in a combat. The speed is a text, because some also fly or swim. The
 * darkvision is how many metres it sees without any light.
 */
public record Stats(Optional<Integer> armorClass, int initiativeBonus, String speed, double darkvision) {

    public static final Stats UNKNOWN = new Stats(Optional.empty(), 0, "");

    private static final int MOST_ARMOR = 99;
    private static final int BIGGEST_BONUS = 50;
    private static final int MAX_SPEED_LENGTH = 120;
    private static final double MOST_DARKVISION = 300;

    public Stats {
        Objects.requireNonNull(armorClass, "armorClass");
        if (armorClass.filter(value -> value < 0 || value > MOST_ARMOR).isPresent()
                || initiativeBonus < -BIGGEST_BONUS
                || initiativeBonus > BIGGEST_BONUS
                || !(darkvision >= 0 && darkvision <= MOST_DARKVISION)) {
            throw new RefusedException(TabletopProblem.NUMBERS_NOT_VALID);
        }
        speed = speed.isBlank() ? "" : Texts.name(speed, MAX_SPEED_LENGTH, TabletopProblem.NUMBERS_NOT_VALID);
    }

    /** Like most people, who see nothing without a light. */
    public Stats(Optional<Integer> armorClass, int initiativeBonus, String speed) {
        this(armorClass, initiativeBonus, speed, 0);
    }
}
