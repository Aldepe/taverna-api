package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Cover;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.tabletop.MapShelf;

/** What a page has before its pieces: its titles, its tags, its map... */
@UseCase
public class EditPage {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final MapShelf maps;

    EditPage(Scribe scribe, PageRepositoryPort pages, MapShelf maps) {
        this.scribe = scribe;
        this.pages = pages;
        this.maps = maps;
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void execute(CampaignId campaign, AccountId who, PageId id, Cover cover, int version) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        if (page.version() != version) {
            throw new RefusedException(StoryProblem.PAGE_CHANGED);
        }
        cover.map().ifPresent(map -> maps.check(campaign, map));
        scribe.change(page, () -> pages.save(page.covered(cover)));
    }
}
