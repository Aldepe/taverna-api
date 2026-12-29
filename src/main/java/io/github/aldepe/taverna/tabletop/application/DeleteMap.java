package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import java.time.Clock;
import java.util.Optional;

/** With its image, its tokens and its drawings. If it was on the table, the table stays empty. */
@UseCase
public class DeleteMap {

    private final Desk desk;
    private final BattleMapRepositoryPort maps;
    private final HandsPort hands;
    private final ImageLibrary images;
    private final TableEventsPort events;

    public DeleteMap(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            HandsPort hands,
            ImageLibrary images,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.maps = maps;
        this.hands = hands;
        this.images = images;
        this.events = events;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who) {
        var turn = desk.turnOfDm(campaign, who);
        var open = turn.open(id);
        if (open.onTable()) {
            events.publish(new TableChanged(turn.change(table -> table.showing(Optional.empty()))));
        }
        hands.in(campaign).stream()
                .filter(held -> held.map().id().equals(id))
                .forEach(held -> hands.letGo(held.token().id()));
        maps.delete(id);
        images.delete(open.map().image());
    }
}
