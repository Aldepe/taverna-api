package io.github.aldepe.taverna.story.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface NoteJpaRepository extends JpaRepository<NoteEntity, UUID> {

    Optional<NoteEntity> findByCampaignIdAndId(UUID campaignId, UUID id);

    List<NoteEntity> findByCampaignIdOrderByChangedAtDesc(UUID campaignId);

    int countByCampaignIdAndAuthorId(UUID campaignId, UUID authorId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from NoteEntity n where n.id = :id")
    void deleteDirectly(UUID id);
}
