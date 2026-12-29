package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;

@UseCase
public class DeleteCampaign {

    private final CampaignRepositoryPort campaigns;
    private final CampaignAccess access;

    public DeleteCampaign(CampaignRepositoryPort campaigns, MembershipRepositoryPort members) {
        this.campaigns = campaigns;
        this.access = new CampaignAccess(members);
    }

    public void execute(CampaignId id, AccountId who) {
        access.asDm(id, who);
        campaigns.delete(id);
    }
}
