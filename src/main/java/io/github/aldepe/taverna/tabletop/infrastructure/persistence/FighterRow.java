package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.domain.Fighter;
import io.github.aldepe.taverna.tabletop.domain.Token;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Optional;
import java.util.UUID;

@Embeddable
record FighterRow(
        @Column(name = "token_id", nullable = false) UUID tokenId, Integer initiative) {

    static FighterRow of(Fighter fighter) {
        return new FighterRow(fighter.token().id().value(), fighter.initiative().orElse(null));
    }

    Fighter toFighter(Token token) {
        return new Fighter(token, Optional.ofNullable(initiative));
    }
}
