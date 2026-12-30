package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;
import java.util.Optional;

/**
 * A condition that a creature is under. Only the exhaustion has levels. If it has a last round, it ends by itself with
 * the turn of the creature in that round.
 */
public record State(Condition condition, int level, Optional<Integer> lastRound) {

    private static final int MOST_LEVELS = 6;

    public State {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(lastRound, "lastRound");
        if (level < 1 || level > (condition == Condition.EXHAUSTION ? MOST_LEVELS : 1)) {
            throw new RefusedException(TabletopProblem.STATE_NOT_VALID);
        }
    }

    /** Only the exhaustion goes away little by little. Everything else needs somebody to do something. */
    Optional<State> afterALongRest() {
        if (condition != Condition.EXHAUSTION) {
            return Optional.of(this);
        }
        return level == 1 ? Optional.empty() : Optional.of(new State(condition, level - 1, lastRound));
    }

    boolean isOverAfter(int round) {
        return lastRound.filter(last -> last <= round).isPresent();
    }
}
