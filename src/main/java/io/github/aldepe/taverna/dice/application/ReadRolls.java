package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.dice.domain.SeenRoll;
import io.github.aldepe.taverna.dice.domain.Tally;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** What has been rolled in a campaign, for each one what they saw then. */
@UseCase
public class ReadRolls {

    public static final int MOST = 100;

    private final CampaignSeats seats;
    private final RollRepositoryPort rolls;

    ReadRolls(CampaignSeats seats, RollRepositoryPort rolls) {
        this.seats = seats;
        this.rolls = rolls;
    }

    /** The newest first. */
    public List<SeenRoll> last(CampaignId campaign, AccountId who, Instant before, int most) {
        var viewer = new Viewer(who, seats.asMember(campaign, who).dm());
        return rolls.last(campaign, viewer, before, Math.clamp(most, 1, MOST)).stream()
                .map(roll -> roll.seenBy(viewer))
                .flatMap(Optional::stream)
                .toList();
    }

    /** What the dice of twenty have done for each person in a session. */
    public List<Tally> evening(CampaignId campaign, AccountId who, PageId session) {
        seats.asMember(campaign, who);
        return rolls.talliesOf(campaign, session);
    }
}
