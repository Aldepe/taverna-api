package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.story.domain.PieceKind;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PieceJpaRepository extends JpaRepository<PieceEntity, UUID> {

    List<PieceEntity> findByPageIdOrderByPlaceAscIdAsc(UUID pageId);

    @Query("""
            select c from PieceEntity c join PageEntity p on p.id = c.pageId
            where p.campaignId = :campaign and c.kind in :kinds
            order by p.kind, p.place, c.place""")
    List<PieceEntity> findIn(UUID campaign, Collection<PieceKind> kinds);

    /** A mention is nothing else than the identifier in the text. */
    @Query("""
            select c from PieceEntity c join PageEntity p on p.id = c.pageId
            where p.campaignId = :campaign and (c.linkId = :page or c.content like concat('%(page:', :mention, ')%'))
            order by p.kind, p.place, c.place""")
    List<PieceEntity> findPointingAt(UUID campaign, UUID page, String mention);

    @Query("""
            select c from PieceEntity c join PageEntity p on p.id = c.pageId
            where p.campaignId = :campaign and (c.linkId is not null or c.content like '%(page:%')
            order by p.kind, p.place, c.place""")
    List<PieceEntity> findPointing(UUID campaign);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from piece where id = :id", nativeQuery = true)
    void deleteDirectly(UUID id);
}
