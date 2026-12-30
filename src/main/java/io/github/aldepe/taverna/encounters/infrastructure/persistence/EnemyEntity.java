package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.EnemyId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "enemy")
class EnemyEntity {

    @Id
    private UUID id;

    @Column(name = "encounter_id", nullable = false, updatable = false)
    private UUID encounterId;

    @Column(nullable = false)
    private int place;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;

    @Column(name = "person_id")
    private UUID personId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int count;

    @Column(name = "hit_points")
    private Integer hitPoints;

    @Column(name = "armor_class")
    private Integer armorClass;

    @ElementCollection
    @CollectionTable(name = "enemy_spot", joinColumns = @JoinColumn(name = "enemy_id"))
    @OrderColumn(name = "place")
    @BatchSize(size = 100)
    private List<SpotRow> spots = new ArrayList<>();

    /** For Hibernate. */
    protected EnemyEntity() {}

    EnemyEntity(PageId encounter, Enemy enemy, int place) {
        this.id = enemy.id().value();
        this.encounterId = encounter.value();
        edit(enemy, place);
    }

    UUID id() {
        return id;
    }

    final void edit(Enemy enemy, int newPlace) {
        this.place = newPlace;
        this.monsterId = enemy.monster().value();
        this.personId = enemy.person().map(PageId::value).orElse(null);
        this.name = enemy.name();
        this.count = enemy.count();
        this.hitPoints = enemy.hitPoints().orElse(null);
        this.armorClass = enemy.armorClass().orElse(null);
        var newSpots = enemy.spots().stream().map(SpotRow::of).toList();
        if (!spots.equals(newSpots)) {
            spots.clear();
            spots.addAll(newSpots);
        }
    }

    Enemy toEnemy() {
        return new Enemy(
                new EnemyId(id),
                new EntryId(monsterId),
                Optional.ofNullable(personId).map(PageId::new),
                name,
                count,
                Optional.ofNullable(hitPoints),
                Optional.ofNullable(armorClass),
                spots.stream().map(SpotRow::toSpot).toList());
    }
}
