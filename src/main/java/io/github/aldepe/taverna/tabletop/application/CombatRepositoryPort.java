package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import java.util.Optional;

public interface CombatRepositoryPort {

    Optional<Combat> on(MapId map);

    /** Also the first time. */
    void save(Combat combat);

    void delete(MapId map);
}
