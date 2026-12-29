package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import java.util.List;
import java.util.Optional;

public interface BattleMapRepositoryPort {

    Optional<BattleMap> find(CampaignId campaign, MapId id);

    /** The last one that was created goes first. */
    List<BattleMap> in(CampaignId campaign);

    void add(BattleMap map);

    /** Refuses when the version is not the one that is saved. */
    BattleMap save(BattleMap map);

    /** With everything on it. */
    void delete(MapId id);
}
