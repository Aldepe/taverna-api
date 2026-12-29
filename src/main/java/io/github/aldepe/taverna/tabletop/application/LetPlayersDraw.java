package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import java.time.Clock;

/** The DM decides at each moment. What is already drawn stays. */
@UseCase
public class LetPlayersDraw {

    private final Desk desk;
    private final TableEventsPort events;

    public LetPlayersDraw(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.events = events;
    }

    public void execute(CampaignId campaign, AccountId who, boolean allowed) {
        var turn = desk.turnOfDm(campaign, who);
        if (turn.table().playersDraw() != allowed) {
            events.publish(new TableChanged(turn.change(table -> table.lettingPlayersDraw(allowed))));
        }
    }
}
