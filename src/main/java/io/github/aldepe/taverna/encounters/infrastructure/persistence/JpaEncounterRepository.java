package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.encounters.application.EncounterRepositoryPort;
import io.github.aldepe.taverna.encounters.domain.Encounter;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaEncounterRepository implements EncounterRepositoryPort {

    private final EncounterJpaRepository encounters;
    private final EnemyJpaRepository enemies;
    private final EntityManager entities;
    private final Clock clock;

    JpaEncounterRepository(
            EncounterJpaRepository encounters, EnemyJpaRepository enemies, EntityManager entities, Clock clock) {
        this.encounters = encounters;
        this.enemies = enemies;
        this.entities = entities;
        this.clock = clock;
    }

    @Override
    public Optional<Encounter> find(PageId page) {
        return encounters.findById(page.value()).map(encounter -> encounter.toEncounter(enemiesOf(page.value())));
    }

    @Override
    public List<Encounter> in(CampaignId campaign) {
        return encounters.findByCampaignId(campaign.value()).stream()
                .map(encounter -> encounter.toEncounter(enemiesOf(encounter.pageId())))
                .toList();
    }

    private List<Enemy> enemiesOf(UUID encounter) {
        return enemies.findByEncounterIdOrderByPlaceAsc(encounter).stream()
                .map(EnemyEntity::toEnemy)
                .toList();
    }

    @Override
    public Optional<Party> lastParty(CampaignId campaign) {
        return encounters
                .findFirstByCampaignIdOrderByChangedAtDesc(campaign.value())
                .map(EncounterEntity::party);
    }

    @Override
    public void save(Encounter encounter) {
        var id = encounter.page().value();
        encounters
                .findById(id)
                .ifPresentOrElse(
                        row -> row.edit(encounter, clock.instant()),
                        () -> entities.persist(new EncounterEntity(encounter, clock.instant())));
        var before = enemies.findByEncounterIdOrderByPlaceAsc(id).stream().collect(toMap(EnemyEntity::id, identity()));
        for (var place = 0; place < encounter.enemies().size(); place++) {
            var enemy = encounter.enemies().get(place);
            var row = before.remove(enemy.id().value());
            if (row == null) {
                entities.persist(new EnemyEntity(encounter.page(), enemy, place));
            } else {
                row.edit(enemy, place);
            }
        }
        before.values().forEach(entities::remove);
    }
}
