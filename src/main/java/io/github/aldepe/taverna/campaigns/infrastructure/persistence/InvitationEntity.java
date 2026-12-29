package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Invitation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "campaign_invitation")
class InvitationEntity {

    @Id
    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(nullable = false)
    private String secret;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "max_uses", nullable = false)
    private int maxUses;

    @Column(nullable = false)
    private int uses;

    /** For Hibernate. */
    protected InvitationEntity() {}

    InvitationEntity(Invitation invitation) {
        this.campaignId = invitation.campaign().value();
        this.secret = invitation.secret();
        this.createdAt = invitation.createdAt();
        this.expiresAt = invitation.expiresAt();
        this.maxUses = invitation.maxUses();
        this.uses = invitation.uses();
    }

    Invitation toInvitation() {
        return new Invitation(new CampaignId(campaignId), secret, createdAt, expiresAt, maxUses, uses);
    }
}
