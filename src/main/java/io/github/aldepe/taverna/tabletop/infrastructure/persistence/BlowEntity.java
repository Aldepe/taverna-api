package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.tabletop.domain.Blow;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** With the name that the creature had, because this stays when the creature has gone. */
@Entity
@Table(name = "blow")
class BlowEntity {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Column(name = "creature_id", nullable = false, updatable = false)
    private UUID creatureId;

    @Column(name = "creature_name", nullable = false, updatable = false)
    private String creatureName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private BlowKind kind;

    @Column(nullable = false, updatable = false)
    private int amount;

    @Column(nullable = false, updatable = false)
    private int health;

    @Column(name = "temporary_health", nullable = false, updatable = false)
    private int temporaryHealth;

    @Column(name = "account_id", updatable = false)
    private UUID accountId;

    @Column(name = "struck_at", nullable = false, updatable = false)
    private Instant struckAt;

    @Column(nullable = false)
    private boolean undone;

    /** For Hibernate. */
    protected BlowEntity() {}

    BlowEntity(Creature creature, Blow blow) {
        this.id = blow.id().value();
        this.campaignId = creature.campaign().value();
        this.creatureId = creature.id().value();
        this.creatureName = creature.look().name();
        this.kind = blow.kind();
        this.amount = blow.amount();
        this.health = blow.health();
        this.temporaryHealth = blow.temporary();
        this.accountId = blow.by().map(AccountId::value).orElse(null);
        this.struckAt = blow.at();
        this.undone = blow.undone();
    }

    void undo() {
        this.undone = true;
    }

    Blow toBlow() {
        return new Blow(
                new BlowId(id),
                new CreatureId(creatureId),
                kind,
                amount,
                health,
                temporaryHealth,
                Optional.ofNullable(accountId).map(AccountId::new),
                struckAt,
                undone);
    }
}
