package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.tabletop.application.CombatRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaCombatRepository implements CombatRepositoryPort {

    private final CombatJpaRepository combats;
    private final TokenJpaRepository tokens;

    JpaCombatRepository(CombatJpaRepository combats, TokenJpaRepository tokens) {
        this.combats = combats;
        this.tokens = tokens;
    }

    @Override
    public Optional<Combat> on(MapId map) {
        return combats.findById(map.value()).map(row -> {
            var fighting = tokens.findThese(row.tokens()).stream()
                    .map(TokenEntity::toToken)
                    .collect(toMap(token -> token.id().value(), token -> token));
            return row.toCombat(fighting);
        });
    }

    @Override
    public void save(Combat combat) {
        combats.findById(combat.map().value())
                .orElseGet(() -> combats.save(new CombatEntity(combat.map())))
                .edit(combat);
    }

    @Override
    public void delete(MapId map) {
        combats.deleteById(map.value());
    }
}
