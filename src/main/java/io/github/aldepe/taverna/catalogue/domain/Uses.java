package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;
import java.util.Optional;

/**
 * How many times something can be used, and when it comes back. In its own lair, a monster may have one more. What
 * recharges does it when a die of six gives this number or more.
 */
public record Uses(UsesPer per, int times, Optional<Integer> timesInLair, Optional<Integer> from) {

    private static final int MOST_TIMES = 20;
    private static final int SIDES = 6;

    public Uses {
        Objects.requireNonNull(per, "per");
        Objects.requireNonNull(timesInLair, "timesInLair");
        Objects.requireNonNull(from, "from");
        var isWrong = times < 1
                || times > MOST_TIMES
                || timesInLair.filter(more -> more < times || more > MOST_TIMES).isPresent()
                || (per == UsesPer.RECHARGE) != from.isPresent()
                || from.filter(least -> least < 2 || least > SIDES).isPresent();
        if (isWrong) {
            throw new RefusedException(CatalogueProblem.MONSTER_NOT_VALID);
        }
    }

    public int times(boolean inLair) {
        return inLair ? timesInLair.orElse(times) : times;
    }
}
