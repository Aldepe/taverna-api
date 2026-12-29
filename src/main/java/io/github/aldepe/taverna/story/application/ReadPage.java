package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.SeenPage;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.List;

/** A page, and where else it comes out. */
@UseCase
public class ReadPage {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;

    ReadPage(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
    }

    /** It is mentioned in the pages where this person can read that. */
    public record Answer(SeenPage page, List<PageId> mentionedIn) {}

    public Answer execute(CampaignId campaign, PageId id, AccountId who) {
        var viewer = scribe.member(campaign, who);
        var page = pages.find(campaign, id)
                .map(scribe::open)
                .flatMap(open -> open.seenBy(viewer))
                .orElseThrow(() -> new RefusedException(StoryProblem.PAGE_NOT_FOUND));
        return new Answer(page, mentionsOf(campaign, id, viewer));
    }

    private List<PageId> mentionsOf(CampaignId campaign, PageId id, Viewer viewer) {
        var mentions = pieces.pointingAt(campaign, id).stream()
                .filter(piece -> !piece.page().equals(id) && piece.visibleTo(viewer))
                .map(Piece::page)
                .distinct()
                .toList();
        var shown = pages.readersOf(campaign, mentions);
        return mentions.stream().filter(page -> shown.to(viewer, page)).toList();
    }
}
