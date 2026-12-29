package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TokenJpaRepository extends JpaRepository<TokenEntity, UUID> {

    /** Always in the same order, so that two tokens on the same square do not take turns on top. */
    List<TokenEntity> findByMapIdOrderById(UUID mapId);

    @Query("""
            select t from TokenEntity t join BattleMapEntity m on m.id = t.mapId
            where m.campaignId = :campaign and t.ownerId = :owner""")
    List<TokenEntity> findByCampaignAndOwner(UUID campaign, UUID owner);

    int countByMapId(UUID mapId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TokenEntity t where t.id = :id")
    void deleteDirectly(UUID id);
}
