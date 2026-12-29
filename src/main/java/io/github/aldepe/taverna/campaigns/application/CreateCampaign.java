package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Whoever creates a campaign is its DM. */
@UseCase
public class CreateCampaign {

    private final CampaignRepositoryPort campaigns;
    private final MembershipRepositoryPort members;
    private final Clock clock;

    public CreateCampaign(CampaignRepositoryPort campaigns, MembershipRepositoryPort members, Clock clock) {
        this.campaigns = campaigns;
        this.members = members;
        this.clock = clock;
    }

    public Campaign execute(AccountId who, String name, String description) {
        var campaign = Campaign.createdAt(clock.instant(), name, description);
        campaigns.add(campaign);
        members.add(new Membership(campaign.id(), who, Role.DM, campaign.createdAt()));
        return campaign;
    }
}
