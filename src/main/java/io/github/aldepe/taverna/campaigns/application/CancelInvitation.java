package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;

@UseCase
public class CancelInvitation {

    private final InvitationRepositoryPort invitations;
    private final CampaignAccess access;

    public CancelInvitation(InvitationRepositoryPort invitations, MembershipRepositoryPort members) {
        this.invitations = invitations;
        this.access = new CampaignAccess(members);
    }

    public void execute(CampaignId id, AccountId who) {
        access.asDm(id, who);
        invitations.delete(id);
    }
}
