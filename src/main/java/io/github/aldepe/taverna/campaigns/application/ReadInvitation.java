package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** What somebody sees before accepting: which campaign it is and who invites them. */
@UseCase
public class ReadInvitation {

    private final InvitationRepositoryPort invitations;
    private final CampaignRepositoryPort campaigns;
    private final MembershipRepositoryPort members;
    private final AccountDirectory accounts;
    private final Clock clock;

    public ReadInvitation(
            InvitationRepositoryPort invitations,
            CampaignRepositoryPort campaigns,
            MembershipRepositoryPort members,
            AccountDirectory accounts,
            Clock clock) {
        this.invitations = invitations;
        this.campaigns = campaigns;
        this.members = members;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** The campaign is only there for whoever is in it already, to take them straight to it. */
    public record Offer(String campaign, String dm, Optional<CampaignId> alreadyIn) {}

    public Offer execute(String secret, Optional<AccountId> who) {
        var invitation = invitations.find(secret).orElseThrow(ReadInvitation::notValid);
        var id = invitation.campaign();
        var alreadyIn = who.flatMap(account -> members.find(id, account)).map(Membership::campaign);
        if (alreadyIn.isEmpty() && !invitation.worksAt(clock.instant())) {
            throw notValid();
        }
        var dm = members.in(List.of(id)).stream()
                .filter(Membership::isDm)
                .map(Membership::account)
                .toList();
        return new Offer(
                campaigns.find(id).orElseThrow().name(), accounts.namesOf(dm).get(dm.getFirst()), alreadyIn);
    }

    private static RefusedException notValid() {
        return new RefusedException(CampaignProblem.INVITATION_NOT_VALID);
    }
}
