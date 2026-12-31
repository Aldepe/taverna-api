package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import java.util.Optional;

/** What covers each map. Most of them have nothing. */
public interface FogRepositoryPort {

    Optional<Fog> on(MapId map);

    /** Also the first time. The tokens and the drawings that are read after this already know who sees them. */
    void save(MapId map, Fog fog);

    void delete(MapId map);

    /** Nothing is open only for somebody who has left. */
    void forget(CampaignId campaign, AccountId player);
}
