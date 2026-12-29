package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.application.Curtain.Audience;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.Readers;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Optional;
import java.util.UUID;

/**
 * Puts a scene on the screen of everybody, with nothing else than its title and its picture. If a session is being
 * played, it writes down there that this scene has been played. Without a scene, everybody goes back to the map.
 */
@UseCase
public class SetTheStage {

    private final Scribe scribe;
    private final Curtain curtain;
    private final PieceRepositoryPort pieces;

    SetTheStage(Scribe scribe, Curtain curtain, PieceRepositoryPort pieces) {
        this.scribe = scribe;
        this.curtain = curtain;
        this.pieces = pieces;
    }

    public void execute(CampaignId campaign, AccountId who, Optional<PageId> scene) {
        var stage = scribe.turnOfDm(campaign, who);
        scene.map(id -> scribe.page(campaign, id)).ifPresent(page -> {
            if (page.kind() != PageKind.SCENE) {
                throw new RefusedException(StoryProblem.NOT_A_SCENE);
            }
            var everybody = curtain.readers(campaign, Audience.EVERYBODY);
            // The page goes first, so that everybody knows it when it gets to the screen.
            scribe.change(
                    campaign,
                    scribe.withTheOnesThatPointAt(campaign, page.id()),
                    () -> curtain.showAlsoTo(page, everybody));
            stage.session()
                    .map(session -> scribe.page(campaign, session))
                    .ifPresent(session -> scribe.change(session, () -> writeDown(session, page.id(), everybody)));
        });
        scribe.changeStage(stage, it -> it.showing(scene));
    }

    /** It can be one of the scenes that the DM had planned, or another one. */
    private void writeDown(Page session, PageId scene, Readers everybody) {
        var plan = pieces.of(session.id());
        plan.stream()
                .filter(piece -> piece.link().filter(scene::equals).isPresent())
                .findFirst()
                .ifPresentOrElse(
                        piece -> pieces.save(
                                piece.done(true).shownTo(piece.readers().and(everybody))),
                        () -> pieces.add(new Piece(
                                new PieceId(UUID.randomUUID()),
                                session.id(),
                                PieceKind.LINK,
                                Content.EMPTY,
                                Optional.of(scene),
                                Optional.empty(),
                                true,
                                everybody,
                                1 + plan.stream().mapToInt(Piece::place).max().orElse(-1),
                                0)));
    }
}
