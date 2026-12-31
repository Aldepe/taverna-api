package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.Bond;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.Health;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.github.aldepe.taverna.tabletop.domain.Light;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.Nature;
import io.github.aldepe.taverna.tabletop.domain.Stats;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

/** The changes of a campaign wait for each other, so nobody else can be saving the same one. */
@Entity
@Table(name = "creature")
class CreatureEntity {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Column(nullable = false)
    private String name;

    @Column(name = "image_id")
    private UUID imageId;

    @Column
    private String drawing;

    @Enumerated(EnumType.STRING)
    @Column
    private Enamel enamel;

    @Column(nullable = false)
    private double size;

    @Column(name = "owner_id")
    private UUID ownerId;

    /** The three of them are there, or none of them. */
    @Column(name = "max_health")
    private Integer maxHealth;

    @Column(name = "health")
    private Integer health;

    @Column(name = "temporary_health")
    private Integer temporaryHealth;

    @Column(name = "armor_class")
    private Integer armorClass;

    @Column(name = "initiative_bonus", nullable = false)
    private int initiativeBonus;

    @Column(nullable = false)
    private String speed;

    @Column(nullable = false)
    private double darkvision;

    @Enumerated(EnumType.STRING)
    @Column
    private Light light;

    @Column(nullable = false)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "health_shown")
    private HealthShown healthShown;

    @Column(nullable = false)
    private int version;

    /** Reading a map asks for the ones of all its creatures at once. */
    @ElementCollection
    @CollectionTable(name = "creature_state", joinColumns = @JoinColumn(name = "creature_id"))
    @OrderColumn(name = "place")
    @BatchSize(size = 500)
    private List<StateRow> states = new ArrayList<>();

    @Column(name = "monster_id")
    private UUID monsterId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Bond bond;

    @ElementCollection
    @CollectionTable(name = "creature_power", joinColumns = @JoinColumn(name = "creature_id"))
    @OrderColumn(name = "place")
    @BatchSize(size = 500)
    private List<PowerRow> powers = new ArrayList<>();

    /** For Hibernate. */
    protected CreatureEntity() {}

    CreatureEntity(Creature creature) {
        this.id = creature.id().value();
        this.campaignId = creature.campaign().value();
        copy(creature);
    }

    /**
     * It cannot be final. A token that is not loaded with its creature gets a stand-in from Hibernate, and a final method
     * would change the stand-in instead of the creature.
     */
    void edit(Creature creature) {
        copy(creature);
    }

    private void copy(Creature creature) {
        var look = creature.look();
        this.name = look.name();
        this.imageId = look.image().map(ImageId::value).orElse(null);
        this.drawing = look.emblem().map(Emblem::drawing).orElse(null);
        this.enamel = look.emblem().map(Emblem::enamel).orElse(null);
        this.size = look.size();
        this.ownerId = look.owner().map(AccountId::value).orElse(null);
        this.maxHealth = creature.health().map(Health::max).orElse(null);
        this.health = creature.health().map(Health::current).orElse(null);
        this.temporaryHealth = creature.health().map(Health::temporary).orElse(null);
        this.armorClass = creature.stats().armorClass().orElse(null);
        this.initiativeBonus = creature.stats().initiativeBonus();
        this.speed = creature.stats().speed();
        this.darkvision = creature.stats().darkvision();
        this.light = creature.light().orElse(null);
        this.notes = creature.notes();
        this.healthShown = creature.shown().orElse(null);
        this.version = creature.version();
        this.monsterId =
                creature.nature().map(nature -> nature.monster().value()).orElse(null);
        this.bond = creature.bond();
        change(states, creature.states().stream().map(StateRow::of).toList());
        change(
                powers,
                creature.nature().stream()
                        .flatMap(nature -> nature.powers().stream())
                        .map(PowerRow::of)
                        .toList());
    }

    /** Touching a list would write all of it again. */
    private static <T> void change(List<T> rows, List<T> newRows) {
        if (!rows.equals(newRows)) {
            rows.clear();
            rows.addAll(newRows);
        }
    }

    Creature toCreature() {
        return new Creature(
                new CreatureId(id),
                new CampaignId(campaignId),
                new Look(
                        name,
                        Optional.ofNullable(imageId).map(ImageId::new),
                        Optional.ofNullable(drawing).map(it -> new Emblem(it, enamel)),
                        size,
                        Optional.ofNullable(ownerId).map(AccountId::new)),
                Optional.ofNullable(maxHealth).map(max -> new Health(max, health, temporaryHealth)),
                new Stats(Optional.ofNullable(armorClass), initiativeBonus, speed, darkvision),
                states.stream().map(StateRow::toState).toList(),
                Optional.ofNullable(light),
                notes,
                Optional.ofNullable(healthShown),
                Optional.ofNullable(monsterId)
                        .map(monster -> new Nature(
                                new EntryId(monster),
                                powers.stream().map(PowerRow::toSpent).toList())),
                bond,
                version);
    }
}
