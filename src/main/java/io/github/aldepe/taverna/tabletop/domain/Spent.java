package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntSupplier;

/**
 * Something that a creature can only do a few times, and how many it has already done it. What recharges also has the
 * last die that was rolled for it, so that the DM knows why it is still spent.
 */
public record Spent(Power power, int used, Optional<Integer> rolled) {

    public Spent {
        Objects.requireNonNull(power, "power");
        Objects.requireNonNull(rolled, "rolled");
        if (used < 0 || used > power.times()) {
            throw new RefusedException(TabletopProblem.POWER_NOT_VALID);
        }
    }

    public static Spent notYet(Power power) {
        return new Spent(power, 0, Optional.empty());
    }

    Spent used(int times) {
        return new Spent(power, times, Optional.empty());
    }

    Spent whenItsTurnBegins(IntSupplier die) {
        if (used == 0) {
            return notYet(power);
        }
        if (power.comeback() == Comeback.TURN) {
            return used(0);
        }
        return power.from().map(least -> recharged(least, die.getAsInt())).orElse(this);
    }

    private Spent recharged(int least, int rolledNow) {
        return new Spent(power, rolledNow >= least ? 0 : used, Optional.of(rolledNow));
    }
}
