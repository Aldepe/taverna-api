package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface MembershipJpaRepository extends JpaRepository<MembershipEntity, MembershipEntity.Key> {

    @Query("select m from MembershipEntity m where m.key.accountId = :account")
    List<MembershipEntity> findByAccount(UUID account);

    @Query("select m from MembershipEntity m where m.key.campaignId in :campaigns")
    List<MembershipEntity> findByCampaigns(Collection<UUID> campaigns);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from MembershipEntity m where m.key = :key")
    void deleteDirectly(MembershipEntity.Key key);
}
