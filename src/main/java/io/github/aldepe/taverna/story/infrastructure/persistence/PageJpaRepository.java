package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.story.domain.PageKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface PageJpaRepository extends JpaRepository<PageEntity, UUID> {

    /** What is in an act goes before what is not, and the same with the chapters. */
    String IN_THE_ORDER_OF_THE_STORY = """
            left join PageEntity up on up.id = p.parentId
            left join PageEntity top on top.id = up.parentId
            where p.campaignId = :campaign and p.kind in :kinds
            order by case when up.id is null then 1 else 0 end, case when top.id is null then 1 else 0 end,
                     top.place, up.place, p.place, p.id""";

    @Query("select p from PageEntity p " + IN_THE_ORDER_OF_THE_STORY)
    List<PageEntity> findInOrder(UUID campaign, Collection<PageKind> kinds);

    Optional<PageEntity> findFirstByCampaignIdAndEntryIdAndKindOrderByPlaceAscIdAsc(
            UUID campaignId, UUID entryId, PageKind kind);

    List<PageEntity> findByCampaignIdAndKindAndParentIdIsNullOrderByPlaceAscIdAsc(UUID campaignId, PageKind kind);

    List<PageEntity> findByParentIdAndKindOrderByPlaceAscIdAsc(UUID parentId, PageKind kind);

    List<PageEntity> findByParentIdOrderByPlaceAscIdAsc(UUID parentId);

    List<PageEntity> findByCampaignIdAndIdIn(UUID campaignId, Collection<UUID> ids);

    int countByCampaignId(UUID campaignId);

    /** The database takes away what is inside and the links that led to it. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from page where id = :id", nativeQuery = true)
    void deleteDirectly(UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "delete from page_reader r where r.account_id = :reader"
                    + " and exists (select 1 from page p where p.id = r.page_id and p.campaign_id = :campaign)",
            nativeQuery = true)
    void forgetInPages(UUID campaign, UUID reader);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "delete from piece_reader r where r.account_id = :reader and exists (select 1 from piece c"
                    + " join page p on p.id = c.page_id where c.id = r.piece_id and p.campaign_id = :campaign)",
            nativeQuery = true)
    void forgetInPieces(UUID campaign, UUID reader);

    /** The same rules as in the domain, asked to the database all at once. */
    @Query(value = """
            select exists (
                select 1 from page p
                where p.picture_id = :image
                  and (p.shown_to_all
                       or exists (select 1 from page_reader r where r.page_id = p.id and r.account_id = :player)))
            or exists (
                select 1 from piece c join page p on p.id = c.page_id
                where c.picture_id = :image
                  and (p.shown_to_all
                       or exists (select 1 from page_reader r where r.page_id = p.id and r.account_id = :player))
                  and (c.shown_to_all
                       or exists (select 1 from piece_reader r where r.piece_id = c.id and r.account_id = :player)))
            """, nativeQuery = true)
    boolean shows(UUID image, UUID player);
}
