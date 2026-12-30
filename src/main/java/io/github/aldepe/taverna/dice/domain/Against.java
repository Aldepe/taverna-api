package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.rulebook.Ability;
import java.util.Objects;

/** What whoever gets it has to roll, and whether that takes half of it away. */
public record Against(Ability ability, int difficulty, boolean half) {

    public Against {
        Objects.requireNonNull(ability, "ability");
    }
}
