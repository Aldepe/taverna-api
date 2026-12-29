package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.ArrayList;
import java.util.Optional;

/** Takes a page to another place of the story. */
@UseCase
public class MovePage {

    private final Scribe scribe;
    private final PageRepositoryPort pages;

    MovePage(Scribe scribe, PageRepositoryPort pages) {
        this.scribe = scribe;
        this.pages = pages;
    }

    /** It goes behind another one of the same row. Without it, or if it has just gone, it is the first one. */
    public void execute(
            CampaignId campaign, AccountId who, PageId id, Optional<PageId> parent, Optional<PageId> behind) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        parent.ifPresent(it -> checkThatItCanBeIn(page, scribe.page(campaign, it)));
        var row = new ArrayList<>(pages.row(campaign, page.kind(), parent));
        row.removeIf(other -> other.id().equals(id));
        row.add(1 + behind.map(row.stream().map(Page::id).toList()::indexOf).orElse(-1), page);
        scribe.change(page, () -> {
            for (var i = 0; i < row.size(); i++) {
                pages.save(row.get(i).in(parent, i));
            }
        });
    }

    private void checkThatItCanBeIn(Page page, Page parent) {
        if (!page.kind().canBeIn(parent.kind())) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
        // A city inside one of its own streets would never be found again.
        for (var up = Optional.of(parent);
                up.isPresent();
                up = up.get().parent().map(it -> scribe.page(page.campaign(), it))) {
            if (up.get().id().equals(page.id())) {
                throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
            }
        }
    }
}
