package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.application.FogRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaFogRepository implements FogRepositoryPort {

    private final FogJpaRepository fogs;

    JpaFogRepository(FogJpaRepository fogs) {
        this.fogs = fogs;
    }

    @Override
    public Optional<Fog> on(MapId map) {
        return fogs.findById(map.value()).map(FogEntity::toFog);
    }

    @Override
    public void save(MapId map, Fog fog) {
        fogs.findById(map.value()).ifPresentOrElse(row -> row.edit(fog), () -> {
            var row = new FogEntity(map, fog.mesh());
            row.edit(fog);
            fogs.save(row);
        });
    }

    @Override
    public void delete(MapId map) {
        fogs.deleteById(map.value());
    }

    @Override
    public void forget(CampaignId campaign, AccountId player) {
        fogs.forget(campaign.value(), player.value());
    }
}
