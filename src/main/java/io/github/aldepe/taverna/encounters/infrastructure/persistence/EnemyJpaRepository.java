package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EnemyJpaRepository extends JpaRepository<EnemyEntity, UUID> {
    List<EnemyEntity> findByEncounterIdOrderByPlaceAsc(UUID encounterId);
}
