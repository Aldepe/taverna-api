package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.application.CampaignDetails.Member;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@UseCase
public class ReadCampaign {

    /** The DM first, and the players in the order they arrived. */
    private static final Comparator<Membership> AROUND_THE_TABLE =
            Comparator.comparing(Membership::role).thenComparing(Membership::joinedAt);

    private final CampaignRepositoryPort campaigns;
    private final MembershipRepositoryPort members;
    private final InvitationRepositoryPort invitations;
    private final AccountDirectory accounts;
    private final CampaignAccess access;

    public ReadCampaign(
            CampaignRepositoryPort campaigns,
            MembershipRepositoryPort members,
            InvitationRepositoryPort invitations,
            AccountDirectory accounts) {
        this.campaigns = campaigns;
        this.members = members;
        this.invitations = invitations;
        this.accounts = accounts;
        this.access = new CampaignAccess(members);
    }

    public CampaignDetails execute(CampaignId id, AccountId who) {
        var me = access.asMember(id, who);
        var group = members.in(List.of(id)).stream().sorted(AROUND_THE_TABLE).toList();
        var names = accounts.namesOf(group.stream().map(Membership::account).toList());
        Optional<Invitation> invitation = me.isDm() ? invitations.of(id) : Optional.empty();
        return new CampaignDetails(
                campaigns.find(id).orElseThrow(),
                me.role(),
                group.stream()
                        .map(member -> new Member(
                                member.account(), names.get(member.account()), member.role(), member.joinedAt()))
                        .toList(),
                invitation);
    }
}
