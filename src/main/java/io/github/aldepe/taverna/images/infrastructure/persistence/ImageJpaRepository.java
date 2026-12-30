package io.github.aldepe.taverna.images.infrastructure.persistence;

import io.github.aldepe.taverna.images.domain.ImageKind;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ImageJpaRepository extends JpaRepository<ImageEntity, UUID> {

    List<ImageEntity> findByCampaignIdAndKindOrderByUploadedAtDesc(UUID campaignId, ImageKind kind);

    Optional<ImageEntity> findFirstByCampaignIdAndCopyOf(UUID campaignId, UUID copyOf);

    int countByCampaignId(UUID campaignId);

    int countByAccountId(UUID accountId);

    /** The database takes it off the tokens that were using it. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ImageEntity i where i.id = :id")
    void deleteDirectly(UUID id);
}
