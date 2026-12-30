package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.catalogue.Catalogue.Card;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.StoryEvent.PageHeldUp;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.Subject;
import java.util.Optional;
import java.util.Set;

/**
 * Shows the players something of the catalogue. It stays in their diary as one more page: a spell and a rule are lore, a
 * thing is a thing, and of a monster they only get its name and what it looks like.
 */
@UseCase
public class ShowEntry {

    private final Scribe scribe;
    private final Curtain curtain;
    private final PageRepositoryPort pages;
    private final Catalogue catalogue;
    private final ImageLibrary images;
    private final StoryEventsPort events;

    ShowEntry(
            Scribe scribe,
            Curtain curtain,
            PageRepositoryPort pages,
            Catalogue catalogue,
            ImageLibrary images,
            StoryEventsPort events) {
        this.scribe = scribe;
        this.curtain = curtain;
        this.pages = pages;
        this.catalogue = catalogue;
        this.images = images;
        this.events = events;
    }

    /**
     * The identifier is for the page, if there is not one about it yet. Says which one it is in the end. Whoever already
     * knew it gets it in front of them again, because the same spell can come out every evening.
     */
    public PageId execute(
            CampaignId campaign, AccountId who, PageId id, EntryId entry, boolean everybody, Set<AccountId> some) {
        scribe.turnOfDm(campaign, who);
        var card = catalogue.card(entry, who);
        var readers = curtain.readers(campaign, new Audience(everybody, some));
        var known = pages.about(campaign, entry, kindOf(card));
        var page = known.orElseGet(() -> begun(campaign, id, card));
        var after = page.readers().and(readers);
        if (known.isPresent() && after.equals(page.readers())) {
            events.publish(new PageHeldUp(scribe.open(page), readers));
            return page.id();
        }
        scribe.change(campaign, scribe.withTheOnesThatPointAt(campaign, page.id()), () -> {
            if (known.isEmpty()) {
                pages.add(page);
            }
            curtain.showAlsoTo(page, readers);
        });
        return page.id();
    }

    private static PageKind kindOf(Card card) {
        return switch (card.kind()) {
            case MONSTER -> PageKind.CREATURE;
            case SPELL, RULE, CLASS, SUBCLASS, SPECIES, BACKGROUND, FEAT -> PageKind.LORE;
            case EQUIPMENT, MAGIC_ITEM -> PageKind.ITEM;
        };
    }

    private Page begun(CampaignId campaign, PageId id, Card card) {
        if (pages.find(campaign, id).isPresent()) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
        if (pages.count(campaign) >= AddPage.MAX_PAGES) {
            throw new RefusedException(StoryProblem.TOO_MANY_PAGES);
        }
        var kind = kindOf(card);
        var last = pages.row(campaign, kind, Optional.empty()).stream()
                .mapToInt(Page::place)
                .max();
        return Page.begun(id, campaign, kind, card.name(), Optional.empty(), last.orElse(-1) + 1)
                .about(Optional.of(new Subject(Optional.of(card.id()), card.emblem())))
                .pictured(card.face().map(face -> images.faceIn(campaign, face)));
    }
}
