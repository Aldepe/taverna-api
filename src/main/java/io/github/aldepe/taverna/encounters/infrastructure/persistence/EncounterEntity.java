package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import io.github.aldepe.taverna.encounters.domain.Encounter;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The changes of a campaign wait for each other, so nobody else can be saving the same one. */
@Entity
@Table(name = "encounter")
class EncounterEntity {

    @Id
    @Column(name = "page_id")
    private UUID pageId;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Column(nullable = false)
    private int characters;

    @Column(nullable = false)
    private int level;

    @Column(name = "in_lair", nullable = false)
    private boolean inLair;

    @Column(name = "map_id")
    private UUID mapId;

    @Column(name = "begun_at")
    private Instant begunAt;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    /** For Hibernate. */
    protected EncounterEntity() {}

    EncounterEntity(Encounter encounter, Instant now) {
        this.pageId = encounter.page().value();
        this.campaignId = encounter.campaign().value();
        edit(encounter, now);
    }

    final void edit(Encounter encounter, Instant now) {
        this.characters = encounter.party().characters();
        this.level = encounter.party().level();
        this.inLair = encounter.inLair();
        this.mapId = encounter.map().map(MapId::value).orElse(null);
        this.begunAt = encounter.begunAt().orElse(null);
        this.changedAt = now;
    }

    UUID pageId() {
        return pageId;
    }

    Party party() {
        return new Party(characters, level);
    }

    Encounter toEncounter(List<Enemy> enemies) {
        return new Encounter(
                new PageId(pageId),
                new CampaignId(campaignId),
                party(),
                inLair,
                Optional.ofNullable(mapId).map(MapId::new),
                enemies,
                Optional.ofNullable(begunAt));
    }
}
