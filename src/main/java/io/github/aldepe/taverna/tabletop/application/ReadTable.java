package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.GameTable;

/** What is on the table, for anybody in the campaign. */
@UseCase
public class ReadTable {

    private final CampaignSeats seats;
    private final GameTableRepositoryPort tables;

    public ReadTable(CampaignSeats seats, GameTableRepositoryPort tables) {
        this.seats = seats;
        this.tables = tables;
    }

    public record Answer(GameTable table, boolean dm) {}

    public Answer execute(CampaignId campaign, AccountId who) {
        var seat = seats.asMember(campaign, who);
        return new Answer(tables.read(campaign), seat.dm());
    }
}
