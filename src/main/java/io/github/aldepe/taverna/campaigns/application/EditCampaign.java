package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;

@UseCase
public class EditCampaign {

    private final CampaignRepositoryPort campaigns;
    private final CampaignAccess access;

    public EditCampaign(CampaignRepositoryPort campaigns, MembershipRepositoryPort members) {
        this.campaigns = campaigns;
        this.access = new CampaignAccess(members);
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public Campaign execute(CampaignId id, AccountId who, String name, String description, int version) {
        access.asDm(id, who);
        return campaigns.save(campaigns.find(id).orElseThrow().edited(name, description, version));
    }
}
