package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.application.CreatureRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaCreatureRepository implements CreatureRepositoryPort {

    private final CreatureJpaRepository creatures;
    private final EntityManager entities;

    JpaCreatureRepository(CreatureJpaRepository creatures, EntityManager entities) {
        this.creatures = creatures;
        this.entities = entities;
    }

    @Override
    public Optional<Creature> find(CreatureId id) {
        return creatures.findById(id.value()).map(CreatureEntity::toCreature);
    }

    @Override
    public List<Creature> charactersIn(CampaignId campaign) {
        return toCreatures(creatures.findByCampaignIdAndOwnerIdIsNotNullOrderByNameAscIdAsc(campaign.value()));
    }

    @Override
    public List<Creature> of(CampaignId campaign, AccountId owner) {
        return toCreatures(creatures.findByCampaignIdAndOwnerId(campaign.value(), owner.value()));
    }

    @Override
    public int count(CampaignId campaign) {
        return creatures.countByCampaignId(campaign.value());
    }

    @Override
    public void add(Creature creature) {
        entities.persist(new CreatureEntity(creature));
    }

    @Override
    public void save(Creature creature) {
        creatures.findById(creature.id().value()).orElseThrow().edit(creature);
    }

    @Override
    public void delete(CreatureId id) {
        creatures.deleteDirectly(id.value());
    }

    @Override
    public void deleteAbandoned(CampaignId campaign) {
        creatures.deleteAbandoned(campaign.value());
    }

    private static List<Creature> toCreatures(List<CreatureEntity> rows) {
        return rows.stream().map(CreatureEntity::toCreature).toList();
    }
}
