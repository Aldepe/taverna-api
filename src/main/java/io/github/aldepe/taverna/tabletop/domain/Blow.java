package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Points that somebody loses or gets back. What was asked for is one thing, and what it did is another: nobody goes
 * under nothing or over their maximum. To undo it, what counts is what it did.
 */
public record Blow(
        BlowId id,
        CreatureId creature,
        BlowKind kind,
        int amount,
        int health,
        int temporary,
        Optional<AccountId> by,
        Instant at,
        boolean undone) {

    public Blow {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(creature, "creature");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
        checkAmount(amount);
    }

    static void checkAmount(int amount) {
        if (amount < 0 || amount > Health.MOST) {
            throw new RefusedException(TabletopProblem.HEALTH_NOT_VALID);
        }
    }

    public Blow undoneNow() {
        return new Blow(id, creature, kind, amount, health, temporary, by, at, true);
    }
}
