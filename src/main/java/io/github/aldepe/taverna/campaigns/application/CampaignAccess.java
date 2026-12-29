package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;

/** Where every use case begins. For whoever is not in a campaign, it does not exist. */
final class CampaignAccess {

    private final MembershipRepositoryPort members;

    CampaignAccess(MembershipRepositoryPort members) {
        this.members = members;
    }

    Membership asMember(CampaignId campaign, AccountId account) {
        return members.find(campaign, account)
                .orElseThrow(() -> new RefusedException(CampaignProblem.CAMPAIGN_NOT_FOUND));
    }

    Membership asDm(CampaignId campaign, AccountId account) {
        var membership = asMember(campaign, account);
        if (!membership.isDm()) {
            throw new RefusedException(CampaignProblem.ONLY_THE_DM);
        }
        return membership;
    }
}
