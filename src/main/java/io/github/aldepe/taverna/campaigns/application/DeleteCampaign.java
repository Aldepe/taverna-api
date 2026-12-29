package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

@UseCase
public class DeleteCampaign {

    private final CampaignRepositoryPort campaigns;
    private final List<CampaignChanges> others;
    private final CampaignAccess access;

    public DeleteCampaign(
            CampaignRepositoryPort campaigns, MembershipRepositoryPort members, List<CampaignChanges> others) {
        this.campaigns = campaigns;
        this.others = List.copyOf(others);
        this.access = new CampaignAccess(members);
    }

    public void execute(CampaignId id, AccountId who) {
        access.asDm(id, who);
        campaigns.delete(id);
        others.forEach(module -> module.deleted(id));
    }
}
