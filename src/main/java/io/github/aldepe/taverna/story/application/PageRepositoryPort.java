package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.Shown;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PageRepositoryPort {

    Optional<Page> find(CampaignId campaign, PageId id);

    /** The one of this kind that is about something of the catalogue, if there is one already. */
    Optional<Page> about(CampaignId campaign, EntryId entry, PageKind kind);

    /** The ones of each kind are in the order in which the story tells them, from the first act to what is loose. */
    List<Page> in(CampaignId campaign);

    /** All the pages of a kind, wherever they are, in the same order. */
    List<Page> in(CampaignId campaign, PageKind kind);

    /** The pages of a kind that are inside the same one, or in none, in their order. */
    List<Page> row(CampaignId campaign, PageKind kind, Optional<PageId> parent);

    List<Page> inside(PageId parent);

    /** Only of the ones that exist in the campaign. */
    Shown readersOf(CampaignId campaign, Collection<PageId> pages);

    int count(CampaignId campaign);

    void add(Page page);

    void save(Page page);

    /** With its pieces and with the links that led to it. */
    void delete(PageId id);

    /** Nothing is shown any more to somebody who has left. */
    void forget(CampaignId campaign, AccountId reader);

    /** Whether this player can see the image now, on top of a page or inside it. */
    boolean shows(ImageId image, AccountId player);
}
