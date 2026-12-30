package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Optional;

/**
 * Begins a page, the last one of its kind. The web chooses the identifiers, so sending it twice, because the first
 * answer got lost, begins only one.
 */
@UseCase
public class AddPage {

    static final int MAX_PAGES = 1500;

    private final Scribe scribe;
    private final PageRepositoryPort pages;

    AddPage(Scribe scribe, PageRepositoryPort pages) {
        this.scribe = scribe;
        this.pages = pages;
    }

    public void execute(
            CampaignId campaign, AccountId who, PageId id, PageKind kind, String title, Optional<PageId> parent) {
        scribe.turnOfDm(campaign, who);
        if (pages.find(campaign, id).isPresent()) {
            return;
        }
        if (pages.count(campaign) >= MAX_PAGES) {
            throw new RefusedException(StoryProblem.TOO_MANY_PAGES);
        }
        if (kind.comesFromTheCatalogue()) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
        if (parent.map(it -> scribe.page(campaign, it))
                .filter(it -> !kind.canBeIn(it.kind()))
                .isPresent()) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
        var last =
                pages.row(campaign, kind, parent).stream().mapToInt(Page::place).max();
        var page = Page.begun(id, campaign, kind, title, parent, last.orElse(-1) + 1);
        scribe.change(page, () -> pages.add(page));
    }
}
