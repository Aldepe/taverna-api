package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.MapShelf;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;

@UseCase
public class CheckMap implements MapShelf {

    private final BattleMapRepositoryPort maps;

    public CheckMap(BattleMapRepositoryPort maps) {
        this.maps = maps;
    }

    @Override
    public void check(CampaignId campaign, MapId map) {
        if (maps.find(campaign, map).isEmpty()) {
            throw new RefusedException(TabletopProblem.MAP_NOT_FOUND);
        }
    }
}
