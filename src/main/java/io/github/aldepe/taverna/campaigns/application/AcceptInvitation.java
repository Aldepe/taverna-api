package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.List;

/** Joins the campaign. Whoever is in it already stays as they are and does not spend a use. */
@UseCase
public class AcceptInvitation {

    private final InvitationRepositoryPort invitations;
    private final MembershipRepositoryPort members;
    private final List<CampaignChanges> others;
    private final Clock clock;

    public AcceptInvitation(
            InvitationRepositoryPort invitations,
            MembershipRepositoryPort members,
            List<CampaignChanges> others,
            Clock clock) {
        this.invitations = invitations;
        this.members = members;
        this.others = List.copyOf(others);
        this.clock = clock;
    }

    public CampaignId execute(String secret, AccountId who) {
        var invitation = invitations.findAndHold(secret).orElseThrow(AcceptInvitation::notValid);
        if (members.find(invitation.campaign(), who).isEmpty()) {
            join(invitation, who);
        }
        return invitation.campaign();
    }

    private void join(Invitation invitation, AccountId who) {
        var now = clock.instant();
        if (!invitation.worksAt(now)) {
            throw notValid();
        }
        members.add(new Membership(invitation.campaign(), who, Role.PLAYER, now));
        invitations.put(invitation.usedOnceMore());
        others.forEach(module -> module.joined(invitation.campaign(), who));
    }

    private static RefusedException notValid() {
        return new RefusedException(CampaignProblem.INVITATION_NOT_VALID);
    }
}
