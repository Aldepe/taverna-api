package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.domain.Combat.Turn;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.UUID;

@Embeddable
record TurnRow(
        @Column(name = "token_id", nullable = false) UUID tokenId,
        @Column(nullable = false) int round,
        @Column(nullable = false) boolean secret) {

    static TurnRow of(Turn turn) {
        return new TurnRow(turn.who().value(), turn.round(), turn.secret());
    }

    Turn toTurn() {
        return new Turn(new TokenId(tokenId), round, secret);
    }
}
