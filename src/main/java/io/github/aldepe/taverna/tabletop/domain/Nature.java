package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntSupplier;

/**
 * Which monster of the catalogue a creature is, and what it has left of what it can only do a few times. Only the DM
 * knows it. The catalogue is only needed to read its sheet: everything to play with it is here.
 */
public record Nature(EntryId monster, List<Spent> powers) {

    public static final int MOST_POWERS = 60;

    public Nature {
        Objects.requireNonNull(monster, "monster");
        powers = List.copyOf(powers);
        if (powers.size() > MOST_POWERS) {
            throw new RefusedException(TabletopProblem.POWER_NOT_VALID);
        }
    }

    public static Nature of(EntryId monster, List<Power> powers) {
        return new Nature(monster, powers.stream().map(Spent::notYet).toList());
    }

    /** They never change their order, so each one is known by its place. */
    Nature using(int place, int times) {
        if (place < 0 || place >= powers.size()) {
            throw new RefusedException(TabletopProblem.POWER_NOT_VALID);
        }
        var others = new ArrayList<>(powers);
        others.set(place, powers.get(place).used(times));
        return new Nature(monster, others);
    }

    Nature whenItsTurnBegins(IntSupplier die) {
        return new Nature(
                monster,
                powers.stream().map(spent -> spent.whenItsTurnBegins(die)).toList());
    }
}
