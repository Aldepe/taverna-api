package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.domain.SeenCreature;
import java.util.List;

/** The creatures that somebody plays with, as each person can see them. They are here also when they are on no map. */
@UseCase
public class ListCharacters {

    private final CampaignSeats seats;
    private final GameTableRepositoryPort tables;
    private final CreatureRepositoryPort creatures;

    public ListCharacters(CampaignSeats seats, GameTableRepositoryPort tables, CreatureRepositoryPort creatures) {
        this.seats = seats;
        this.tables = tables;
        this.creatures = creatures;
    }

    /** At the moment of the last change that the stamp says. */
    public record Answer(long stamp, List<SeenCreature> characters) {}

    public Answer execute(CampaignId campaign, AccountId who) {
        var viewer = new Viewer(who, seats.asMember(campaign, who).dm());
        // The table goes first. A change that slips in after it is told again, and that does no harm.
        var table = tables.read(campaign);
        return new Answer(
                table.stamp(),
                creatures.charactersIn(campaign).stream()
                        .map(creature -> creature.seenBy(viewer, table.healthRules()))
                        .toList());
    }
}
