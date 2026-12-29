package io.github.aldepe.taverna.story.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface StageJpaRepository extends JpaRepository<StageEntity, UUID> {

    @Modifying
    @Query(value = "insert into stage (campaign_id) values (:campaign) on conflict do nothing", nativeQuery = true)
    void addIfMissing(UUID campaign);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StageEntity s where s.campaignId = :campaign")
    Optional<StageEntity> findAndLock(UUID campaign);

    @Query(value = "select account_id from session_guest where page_id = :session", nativeQuery = true)
    List<UUID> findGuests(UUID session);

    @Modifying(flushAutomatically = true)
    @Query(
            value = "insert into session_guest (page_id, account_id) values (:session, :guest) on conflict do nothing",
            nativeQuery = true)
    void addGuest(UUID session, UUID guest);
}
