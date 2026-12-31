package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Witnesses;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Every token and every drawing that comes out of the database goes by here to know who sees it. If each use case had to
 * remember that there can be fog, one day one of them would forget.
 */
@Component
class UnderTheFog {

    private final FogJpaRepository fogs;

    UnderTheFog(FogJpaRepository fogs) {
        this.fogs = fogs;
    }

    List<Token> tokens(List<TokenEntity> rows) {
        var known = new Known();
        return rows.stream()
                .map(row -> row.toToken(known.witnesses(row.mapId(), fog -> fog.at(row.at()))))
                .toList();
    }

    List<Drawing> drawings(List<DrawingEntity> rows) {
        var known = new Known();
        return rows.stream()
                .map(row -> row.toDrawing(known.witnesses(row.mapId(), fog -> fog.whoKnows(row.places()))))
                .toList();
    }

    /** Most of the time all of them are on the same map. */
    private final class Known {

        private final Map<UUID, Optional<Fog>> all = new HashMap<>();

        Witnesses witnesses(UUID map, Function<Fog, Witnesses> who) {
            return all.computeIfAbsent(map, id -> fogs.findById(id).map(FogEntity::toFog))
                    .map(who)
                    .orElse(Witnesses.EVERYBODY);
        }
    }
}
