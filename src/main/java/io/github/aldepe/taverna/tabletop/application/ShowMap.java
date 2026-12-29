package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import java.util.Optional;

/** Puts a map on the table, and everybody goes to it. Without a map, it clears the table. */
@UseCase
public class ShowMap {

    private final Desk desk;
    private final HeldTokens heldTokens;
    private final TableEventsPort events;

    ShowMap(Desk desk, HeldTokens heldTokens, TableEventsPort events) {
        this.desk = desk;
        this.heldTokens = heldTokens;
        this.events = events;
    }

    public void execute(CampaignId campaign, AccountId who, Optional<MapId> map) {
        var turn = desk.turnOfDm(campaign, who);
        map.ifPresent(turn::open);
        if (!turn.table().map().equals(map)) {
            var changed = turn.change(table -> table.showing(map));
            heldTokens.changed(changed);
            events.publish(new TableChanged(changed));
        }
    }
}
