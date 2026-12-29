package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import java.time.Clock;

/** The players do not know anything about it until the DM puts it on the table. */
@UseCase
public class AddMap {

    private final CampaignSeats seats;
    private final BattleMapRepositoryPort maps;
    private final ImageLibrary images;
    private final Clock clock;

    public AddMap(CampaignSeats seats, BattleMapRepositoryPort maps, ImageLibrary images, Clock clock) {
        this.seats = seats;
        this.maps = maps;
        this.images = images;
        this.clock = clock;
    }

    public BattleMap execute(CampaignId campaign, AccountId who, String name, Grid grid, byte[] content, byte[] small) {
        seats.asDm(campaign, who);
        var image = images.keepMap(campaign, name, content, small);
        var map = BattleMap.createdAt(clock.instant(), campaign, name, image.id(), image.width(), image.height(), grid);
        maps.add(map);
        return map;
    }
}
