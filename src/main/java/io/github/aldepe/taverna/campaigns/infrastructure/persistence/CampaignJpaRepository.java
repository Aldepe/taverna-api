package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CampaignJpaRepository extends JpaRepository<CampaignEntity, UUID> {

    /** The database deletes what is inside. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from CampaignEntity c where c.id = :id")
    void deleteDirectly(UUID id);
}
