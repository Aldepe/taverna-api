package io.github.aldepe.taverna.campaigns.application;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.AccountId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** A campaign as one of its members sees it. Only the DM gets the invitation. */
public record CampaignDetails(Campaign campaign, Role role, List<Member> members, Optional<Invitation> invitation) {

    public CampaignDetails {
        members = List.copyOf(members);
    }

    public record Member(AccountId account, String name, Role role, Instant joinedAt) {}
}
