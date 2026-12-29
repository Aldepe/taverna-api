package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.MapChanged;
import java.time.Clock;

/** Another name or another grid. The tokens stay where they are on the image. */
@UseCase
public class EditMap {

    private final Desk desk;
    private final BattleMapRepositoryPort maps;
    private final TableEventsPort events;

    public EditMap(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.maps = maps;
        this.events = events;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, String name, Grid grid, int version) {
        var turn = desk.turnOfDm(campaign, who);
        var open = turn.open(id);
        var saved = maps.save(open.map().edited(name, grid, version));
        events.publish(new MapChanged(new OpenMap(saved, open.onTable()), turn.stamp()));
    }
}
