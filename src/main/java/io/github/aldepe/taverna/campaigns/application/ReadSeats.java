package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

/** Tells the other modules who is in a campaign. */
@UseCase
public class ReadSeats implements CampaignSeats {

    private final MembershipRepositoryPort members;
    private final CampaignAccess access;

    public ReadSeats(MembershipRepositoryPort members) {
        this.members = members;
        this.access = new CampaignAccess(members);
    }

    @Override
    public Seat asMember(CampaignId campaign, AccountId account) {
        return toSeat(access.asMember(campaign, account));
    }

    @Override
    public Seat asDm(CampaignId campaign, AccountId account) {
        return toSeat(access.asDm(campaign, account));
    }

    @Override
    public List<Seat> in(CampaignId campaign) {
        return members.in(List.of(campaign)).stream()
                .sorted(Membership.AROUND_THE_TABLE)
                .map(ReadSeats::toSeat)
                .toList();
    }

    private static Seat toSeat(Membership membership) {
        return new Seat(membership.account(), membership.isDm());
    }
}
