package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CreatureJpaRepository extends JpaRepository<CreatureEntity, UUID> {

    @Query("select c from CreatureEntity c where c.campaignId = :campaign and (c.ownerId is not null or c.bond <> NONE)"
            + " order by c.name, c.id")
    List<CreatureEntity> findCharacters(UUID campaign);

    List<CreatureEntity> findByCampaignIdAndOwnerId(UUID campaignId, UUID ownerId);

    int countByCampaignId(UUID campaignId);

    /** The database takes away its states. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from creature where id = :id", nativeQuery = true)
    void deleteDirectly(UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "delete from creature c where c.campaign_id = :campaign and c.owner_id is null and c.bond = 'NONE'"
                    + " and not exists (select 1 from token t where t.creature_id = c.id)",
            nativeQuery = true)
    void deleteAbandoned(UUID campaign);
}
