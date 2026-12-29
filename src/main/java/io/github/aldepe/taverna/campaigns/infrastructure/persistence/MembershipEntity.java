package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.AccountId;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "campaign_member")
class MembershipEntity {

    @EmbeddedId
    private Key key;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    /** For Hibernate. */
    protected MembershipEntity() {}

    MembershipEntity(Membership membership) {
        this.key = new Key(membership.campaign().value(), membership.account().value());
        this.role = membership.role();
        this.joinedAt = membership.joinedAt();
    }

    Membership toMembership() {
        return new Membership(new CampaignId(key.campaignId()), new AccountId(key.accountId()), role, joinedAt);
    }

    @Embeddable
    record Key(
            @Column(name = "campaign_id") UUID campaignId,
            @Column(name = "account_id") UUID accountId) {}
}
