package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.identity.AccountRemoval;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;

/** What happens here when an account is about to be deleted. */
@UseCase
public class LeaveEveryCampaign implements AccountRemoval {

    private final MembershipRepositoryPort members;

    public LeaveEveryCampaign(MembershipRepositoryPort members) {
        this.members = members;
    }

    @Override
    public void beforeDeleting(AccountId account) {
        var memberships = members.of(account);
        if (memberships.stream().anyMatch(Membership::isDm)) {
            throw new RefusedException(CampaignProblem.STILL_A_DM);
        }
        memberships.forEach(members::remove);
    }
}
