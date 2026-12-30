package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.TokenId;
import java.util.Objects;
import java.util.Optional;

/** Somebody who is in a combat. Without an initiative they have no turns: it has not been written down yet. */
public record Fighter(Token token, Optional<Integer> initiative) {

    public Fighter {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(initiative, "initiative");
    }

    boolean is(TokenId id) {
        return token.id().equals(id);
    }

    boolean canHaveATurn() {
        return initiative.isPresent() && token.creature().canHaveATurn();
    }

    /** Those who tie are put in order by the DM. Until then, the characters go first, and then whoever is quicker. */
    boolean goesBefore(Fighter other) {
        if (initiative.isEmpty() || other.initiative.isEmpty()) {
            return initiative.isPresent();
        }
        if (!initiative.equals(other.initiative)) {
            return initiative.get() > other.initiative.get();
        }
        var mine = token.creature();
        var theirs = other.token.creature();
        if (mine.isCharacter() != theirs.isCharacter()) {
            return mine.isCharacter();
        }
        return mine.stats().initiativeBonus() > theirs.stats().initiativeBonus();
    }

    boolean tiesWith(Fighter other) {
        return initiative.isPresent() && initiative.equals(other.initiative);
    }
}
