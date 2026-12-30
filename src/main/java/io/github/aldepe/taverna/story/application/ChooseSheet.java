package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.Subject;
import java.util.Optional;

/** How somebody of the story fights: with the numbers of a monster of the catalogue. Only the DM knows it. */
@UseCase
public class ChooseSheet {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final Catalogue catalogue;

    ChooseSheet(Scribe scribe, PageRepositoryPort pages, Catalogue catalogue) {
        this.scribe = scribe;
        this.pages = pages;
        this.catalogue = catalogue;
    }

    /** Without one, this person does not fight. */
    public void execute(CampaignId campaign, AccountId who, PageId id, Optional<EntryId> monster) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        if (page.kind() != PageKind.PERSON) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
        var subject = monster.map(entry -> catalogue.fighter(entry, who).card())
                .map(card -> new Subject(Optional.of(card.id()), Optional.empty()));
        scribe.change(page, () -> pages.save(page.about(subject)));
    }
}
