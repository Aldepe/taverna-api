package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import java.util.List;

/** The maps that are ready, only for the DM. Their names alone would tell the players where they are going. */
@UseCase
public class ListMaps {

    private final CampaignSeats seats;
    private final BattleMapRepositoryPort maps;

    public ListMaps(CampaignSeats seats, BattleMapRepositoryPort maps) {
        this.seats = seats;
        this.maps = maps;
    }

    public List<BattleMap> execute(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return maps.in(campaign);
    }
}
