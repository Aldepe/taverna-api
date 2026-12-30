package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Encounters;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.Subject;
import java.util.Optional;

/** What the encounters can get from the story. */
@UseCase
public class LendPages implements Encounters {

    private final Scribe scribe;

    LendPages(Scribe scribe) {
        this.scribe = scribe;
    }

    @Override
    public Optional<MapId> mapOf(CampaignId campaign, PageId encounter) {
        return find(campaign, encounter, PageKind.ENCOUNTER).cover().map();
    }

    @Override
    public Optional<MapId> hold(CampaignId campaign, PageId encounter, AccountId dm) {
        scribe.turnOfDm(campaign, dm);
        return mapOf(campaign, encounter);
    }

    /** The name is the one of the players, because it is going to be under a medal in front of them. */
    @Override
    public Person person(CampaignId campaign, PageId id) {
        var page = find(campaign, id, PageKind.PERSON);
        return new Person(
                page.cover().titleForThePlayers(),
                page.picture(),
                page.subject().flatMap(Subject::entry));
    }

    private Page find(CampaignId campaign, PageId id, PageKind kind) {
        var page = scribe.page(campaign, id);
        if (page.kind() != kind) {
            throw new RefusedException(StoryProblem.PAGE_NOT_FOUND);
        }
        return page;
    }
}
