package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.HealthRules;
import io.github.aldepe.taverna.tabletop.domain.SeenCreature;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import java.util.List;

/** The creatures that somebody plays with, for the DM to put them on a map. They are here also when they are on none. */
@UseCase
public class ListCharacters {

    private final CampaignSeats seats;
    private final CreatureRepositoryPort creatures;

    public ListCharacters(CampaignSeats seats, CreatureRepositoryPort creatures) {
        this.seats = seats;
        this.creatures = creatures;
    }

    public List<SeenCreature> execute(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        var dm = new Viewer(who, true);
        return creatures.charactersIn(campaign).stream()
                .map(creature -> creature.seenBy(dm, HealthRules.USUAL))
                .toList();
    }
}
