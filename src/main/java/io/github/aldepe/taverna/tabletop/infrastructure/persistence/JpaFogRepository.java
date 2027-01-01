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

    private final FogRows fogs;

    JpaFogRepository(FogRows fogs) {
        this.fogs = fogs;
    }

    @Override
    public Optional<Fog> on(MapId map) {
        return fogs.find(map.value()).map(FogEntity::toFog);
    }

    @Override
    public void save(MapId map, Fog fog) {
        fogs.find(map.value()).ifPresentOrElse(row -> row.edit(fog), () -> {
            var row = new FogEntity(map, fog.mesh());
            row.edit(fog);
            fogs.add(map.value(), row);
        });
    }

    @Override
    public void delete(MapId map) {
        fogs.delete(map.value());
    }

    @Override
    public void forget(CampaignId campaign, AccountId player) {
        fogs.forget(campaign.value(), player.value());
    }
}
