package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.shared.TokenId;
import java.util.Objects;
import java.util.Optional;

/**
 * Who a roll is against, and what has come out of it. The outcome is for an attack, and the portion for the damage, once
 * somebody has decided how much of it gets there.
 */
public record Aim(TokenId token, String name, Optional<Outcome> outcome, Optional<Portion> portion) {

    public Aim {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(portion, "portion");
    }

    Aim withoutPortion() {
        return new Aim(token, name, outcome, Optional.empty());
    }

    Aim settled(Portion how) {
        return new Aim(token, name, outcome, Optional.of(how));
    }
}
