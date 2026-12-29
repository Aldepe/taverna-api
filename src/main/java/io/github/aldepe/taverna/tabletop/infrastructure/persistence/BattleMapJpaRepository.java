package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface BattleMapJpaRepository extends JpaRepository<BattleMapEntity, UUID> {

    List<BattleMapEntity> findByCampaignIdOrderByCreatedAtDesc(UUID campaignId);

    /** The database deletes what is on it. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from BattleMapEntity m where m.id = :id")
    void deleteDirectly(UUID id);
}
