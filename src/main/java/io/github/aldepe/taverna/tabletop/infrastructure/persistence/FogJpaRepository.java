package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface FogJpaRepository extends JpaRepository<FogEntity, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "delete from fog_aside where account_id = :player"
                    + " and map_id in (select id from battle_map where campaign_id = :campaign)",
            nativeQuery = true)
    void forget(UUID campaign, UUID player);
}
