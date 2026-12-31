package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.MapChanged;

/** Another name or another grid. The tokens stay where they are on the image. */
@UseCase
public class EditMap {

    private final Desk desk;
    private final BattleMapRepositoryPort maps;
    private final Lookout lookout;
    private final TableEventsPort events;

    EditMap(Desk desk, BattleMapRepositoryPort maps, Lookout lookout, TableEventsPort events) {
        this.desk = desk;
        this.maps = maps;
        this.lookout = lookout;
        this.events = events;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, String name, Grid grid, int version) {
        var turn = desk.turnOfDm(campaign, who);
        var open = turn.open(id);
        var saved = maps.save(open.map().edited(name, grid, version));
        var map = new OpenMap(saved, open.onTable(), open.fog());
        events.publish(new MapChanged(map, turn.stamp()));
        // With other squares, a torch does not reach as many pixels.
        lookout.look(turn, map);
    }
}
