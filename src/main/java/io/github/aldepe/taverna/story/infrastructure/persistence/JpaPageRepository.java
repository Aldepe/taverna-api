package io.github.aldepe.taverna.story.infrastructure.persistence;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.application.PageRepositoryPort;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.Shown;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;

@Repository
class JpaPageRepository implements PageRepositoryPort {

    private final PageJpaRepository pages;
    private final EntityManager entities;

    JpaPageRepository(PageJpaRepository pages, EntityManager entities) {
        this.pages = pages;
        this.entities = entities;
    }

    @Override
    public Optional<Page> find(CampaignId campaign, PageId id) {
        return pages.findById(id.value())
                .map(PageEntity::toPage)
                .filter(page -> page.campaign().equals(campaign));
    }

    @Override
    public Optional<Page> about(CampaignId campaign, EntryId entry, PageKind kind) {
        return pages.findFirstByCampaignIdAndEntryIdAndKindOrderByPlaceAscIdAsc(campaign.value(), entry.value(), kind)
                .map(PageEntity::toPage);
    }

    @Override
    public List<Page> in(CampaignId campaign) {
        return toPages(pages.findInOrder(campaign.value(), EnumSet.allOf(PageKind.class)));
    }

    @Override
    public List<Page> in(CampaignId campaign, PageKind kind) {
        return toPages(pages.findInOrder(campaign.value(), Set.of(kind)));
    }

    @Override
    public List<Page> row(CampaignId campaign, PageKind kind, Optional<PageId> parent) {
        return toPages(parent.map(it -> pages.findByParentIdAndKindOrderByPlaceAscIdAsc(it.value(), kind))
                .orElseGet(() ->
                        pages.findByCampaignIdAndKindAndParentIdIsNullOrderByPlaceAscIdAsc(campaign.value(), kind)));
    }

    @Override
    public List<Page> inside(PageId parent) {
        return toPages(pages.findByParentIdOrderByPlaceAscIdAsc(parent.value()));
    }

    @Override
    public Shown readersOf(CampaignId campaign, Collection<PageId> which) {
        if (which.isEmpty()) {
            return new Shown(Map.of());
        }
        var ids = which.stream().map(PageId::value).distinct().toList();
        return new Shown(toPages(pages.findByCampaignIdAndIdIn(campaign.value(), ids)).stream()
                .collect(toMap(Page::id, Page::readers)));
    }

    @Override
    public int count(CampaignId campaign) {
        return pages.countByCampaignId(campaign.value());
    }

    @Override
    public void add(Page page) {
        entities.persist(new PageEntity(page));
    }

    @Override
    public void save(Page page) {
        pages.findById(page.id().value()).orElseThrow().edit(page);
    }

    @Override
    public void delete(PageId id) {
        pages.deleteDirectly(id.value());
    }

    @Override
    public void forget(CampaignId campaign, AccountId reader) {
        pages.forgetInPages(campaign.value(), reader.value());
        pages.forgetInPieces(campaign.value(), reader.value());
    }

    @Override
    public boolean shows(ImageId image, AccountId player) {
        return pages.shows(image.value(), player.value());
    }

    private static List<Page> toPages(List<PageEntity> rows) {
        return rows.stream().map(PageEntity::toPage).toList();
    }
}
