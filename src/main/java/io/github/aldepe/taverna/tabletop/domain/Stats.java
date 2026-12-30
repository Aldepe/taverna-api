package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;

/** The numbers of a creature that do not change in a combat. The speed is a text, because some also fly or swim. */
public record Stats(Optional<Integer> armorClass, int initiativeBonus, String speed) {

    public static final Stats UNKNOWN = new Stats(Optional.empty(), 0, "");

    private static final int MOST_ARMOR = 99;
    private static final int BIGGEST_BONUS = 50;
    private static final int MAX_SPEED_LENGTH = 120;

    public Stats {
        Objects.requireNonNull(armorClass, "armorClass");
        if (armorClass.filter(value -> value < 0 || value > MOST_ARMOR).isPresent()
                || initiativeBonus < -BIGGEST_BONUS
                || initiativeBonus > BIGGEST_BONUS) {
            throw new RefusedException(TabletopProblem.NUMBERS_NOT_VALID);
        }
        speed = speed.isBlank() ? "" : Texts.name(speed, MAX_SPEED_LENGTH, TabletopProblem.NUMBERS_NOT_VALID);
    }
}
