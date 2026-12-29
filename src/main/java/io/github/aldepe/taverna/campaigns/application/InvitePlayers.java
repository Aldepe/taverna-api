package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Creates the invitation of a campaign. If there was another one, it stops working. */
@UseCase
public class InvitePlayers {

    private final InvitationRepositoryPort invitations;
    private final CampaignAccess access;
    private final Clock clock;

    public InvitePlayers(InvitationRepositoryPort invitations, MembershipRepositoryPort members, Clock clock) {
        this.invitations = invitations;
        this.access = new CampaignAccess(members);
        this.clock = clock;
    }

    public Invitation execute(CampaignId id, AccountId who, int days, int people) {
        access.asDm(id, who);
        var invitation = Invitation.createdAt(clock.instant(), id, days, people);
        invitations.put(invitation);
        return invitation;
    }
}
