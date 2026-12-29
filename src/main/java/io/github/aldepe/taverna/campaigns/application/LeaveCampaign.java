package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

@UseCase
public class LeaveCampaign {

    private final MembershipRepositoryPort members;
    private final List<CampaignChanges> others;
    private final CampaignAccess access;

    public LeaveCampaign(MembershipRepositoryPort members, List<CampaignChanges> others) {
        this.members = members;
        this.others = List.copyOf(others);
        this.access = new CampaignAccess(members);
    }

    public void execute(CampaignId id, AccountId who) {
        var membership = access.asMember(id, who);
        if (membership.isDm()) {
            throw new RefusedException(CampaignProblem.DM_CANNOT_LEAVE);
        }
        members.remove(membership);
        others.forEach(module -> module.left(id, who));
    }
}
