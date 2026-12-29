package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Set;

/**
 * Shows a part of a page, or takes it back. Whoever gets it also gets to know the page where it is, and the one that it
 * leads to.
 */
@UseCase
public class ShowPiece {

    private final Scribe scribe;
    private final Curtain curtain;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;

    ShowPiece(Scribe scribe, Curtain curtain, PageRepositoryPort pages, PieceRepositoryPort pieces) {
        this.scribe = scribe;
        this.curtain = curtain;
        this.pages = pages;
        this.pieces = pieces;
    }

    /** From now on, exactly these players see it. */
    public void execute(
            CampaignId campaign, AccountId who, PageId id, PieceId which, boolean everybody, Set<AccountId> some) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        var piece = pieces.find(which)
                .filter(it -> it.page().equals(id))
                .orElseThrow(() -> new RefusedException(StoryProblem.PIECE_NOT_FOUND));
        if (!piece.kind().canBeShown()) {
            throw new RefusedException(StoryProblem.NEVER_SHOWN);
        }
        var readers = curtain.readers(campaign, new Audience(everybody, some));
        // The page that it leads to goes first, so that whoever hears about the piece already knows it.
        piece.link().ifPresent(link -> {
            var other = scribe.page(campaign, link);
            scribe.change(
                    campaign, scribe.withTheOnesThatPointAt(campaign, link), () -> curtain.showAlsoTo(other, readers));
        });
        scribe.change(page, () -> {
            pages.save(page.shownTo(page.readers().and(readers)));
            pieces.save(piece.shownTo(piece.readers().changedTo(readers)));
        });
    }
}
