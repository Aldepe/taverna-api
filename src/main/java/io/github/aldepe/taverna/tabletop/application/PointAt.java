package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.PlacePointed;

/** "Look here". Anybody can do it, also when only the DM can draw. */
@UseCase
public class PointAt {

    private final Desk desk;
    private final TableEventsPort events;

    PointAt(Desk desk, TableEventsPort events) {
        this.desk = desk;
        this.events = events;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, Point place) {
        var map = desk.open(campaign, id, desk.member(campaign, who));
        events.publish(new PlacePointed(map, who, map.map().inside(place)));
    }
}
