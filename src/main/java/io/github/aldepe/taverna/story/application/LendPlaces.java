package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Places;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Collection;

/** What the maps of the world can get from the story. */
@UseCase
public class LendPlaces implements Places {

    private final PageRepositoryPort pages;

    LendPlaces(PageRepositoryPort pages) {
        this.pages = pages;
    }

    @Override
    public void check(CampaignId campaign, PageId place) {
        pages.find(campaign, place)
                .filter(page -> page.kind() == PageKind.PLACE)
                .orElseThrow(() -> new RefusedException(StoryProblem.PAGE_NOT_FOUND));
    }

    @Override
    public Known known(CampaignId campaign, Collection<PageId> places) {
        return pages.readersOf(campaign, places)::to;
    }
}
