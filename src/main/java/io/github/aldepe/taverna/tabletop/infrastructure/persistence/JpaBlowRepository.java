package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.application.BlowRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Blow;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaBlowRepository implements BlowRepositoryPort {

    private final BlowJpaRepository blows;
    private final EntityManager entities;

    JpaBlowRepository(BlowJpaRepository blows, EntityManager entities) {
        this.blows = blows;
        this.entities = entities;
    }

    @Override
    public Optional<Blow> find(BlowId id) {
        return blows.findById(id.value()).map(BlowEntity::toBlow);
    }

    @Override
    public void add(Creature creature, Blow blow) {
        entities.persist(new BlowEntity(creature, blow));
    }

    @Override
    public void undo(BlowId id) {
        blows.findById(id.value()).orElseThrow().undo();
    }
}
