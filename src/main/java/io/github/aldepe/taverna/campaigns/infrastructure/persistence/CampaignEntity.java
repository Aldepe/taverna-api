package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "campaign")
class CampaignEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private int version;

    /** For Hibernate. */
    protected CampaignEntity() {}

    CampaignEntity(Campaign campaign) {
        this.id = campaign.id().value();
        this.createdAt = campaign.createdAt();
        edit(campaign);
    }

    final void edit(Campaign campaign) {
        this.name = campaign.name();
        this.description = campaign.description();
    }

    boolean isVersion(int expected) {
        return version == expected;
    }

    Campaign toCampaign() {
        return new Campaign(new CampaignId(id), name, description, createdAt, version);
    }
}
