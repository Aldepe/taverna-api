package io.github.aldepe.taverna.campaigns.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface InvitationJpaRepository extends JpaRepository<InvitationEntity, UUID> {

    Optional<InvitationEntity> findBySecret(String secret);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InvitationEntity i where i.secret = :secret")
    Optional<InvitationEntity> findAndLockBySecret(String secret);

    @Modifying
    @Query("delete from InvitationEntity i where i.campaignId = :campaignId")
    void deleteDirectly(UUID campaignId);
}
