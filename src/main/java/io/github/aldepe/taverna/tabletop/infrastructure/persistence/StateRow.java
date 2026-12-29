package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.domain.State;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.Optional;

@Embeddable
record StateRow(
        @Enumerated(EnumType.STRING) @Column(nullable = false)
        Condition condition,

        @Column(nullable = false) int level,

        @Column(name = "last_round") Integer lastRound) {

    static StateRow of(State state) {
        return new StateRow(state.condition(), state.level(), state.lastRound().orElse(null));
    }

    State toState() {
        return new State(condition, level, Optional.ofNullable(lastRound));
    }
}
