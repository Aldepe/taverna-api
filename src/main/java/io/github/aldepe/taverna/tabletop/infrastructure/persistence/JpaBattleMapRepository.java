package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.application.BattleMapRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** The changes of a campaign wait for each other, so looking at the version once is enough. */
@Repository
class JpaBattleMapRepository implements BattleMapRepositoryPort {

    private final BattleMapJpaRepository maps;
    private final EntityManager entities;

    JpaBattleMapRepository(BattleMapJpaRepository maps, EntityManager entities) {
        this.maps = maps;
        this.entities = entities;
    }

    @Override
    public Optional<BattleMap> find(CampaignId campaign, MapId id) {
        return maps.findById(id.value())
                .map(BattleMapEntity::toMap)
                .filter(map -> map.campaign().equals(campaign));
    }

    @Override
    public List<BattleMap> in(CampaignId campaign) {
        return maps.findByCampaignIdOrderByCreatedAtDesc(campaign.value()).stream()
                .map(BattleMapEntity::toMap)
                .toList();
    }

    @Override
    public void add(BattleMap map) {
        entities.persist(new BattleMapEntity(map));
    }

    @Override
    public BattleMap save(BattleMap map) {
        var saved = maps.findById(map.id().value()).orElseThrow();
        if (!saved.isVersion(map.version())) {
            throw new RefusedException(TabletopProblem.MAP_CHANGED);
        }
        saved.edit(map);
        entities.flush();
        return saved.toMap();
    }

    @Override
    public void delete(MapId id) {
        maps.deleteDirectly(id.value());
    }
}
