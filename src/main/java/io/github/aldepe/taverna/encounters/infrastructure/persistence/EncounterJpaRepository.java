package io.github.aldepe.taverna.encounters.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EncounterJpaRepository extends JpaRepository<EncounterEntity, UUID> {
    List<EncounterEntity> findByCampaignId(UUID campaignId);

    Optional<EncounterEntity> findFirstByCampaignIdOrderByChangedAtDesc(UUID campaignId);
}
