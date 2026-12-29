package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import java.util.Optional;
import java.util.stream.Stream;

/** Deletes a page for good, with its pictures. What was inside it goes one step up, behind what was already there. */
@UseCase
public class DeletePage {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final ImageLibrary images;

    DeletePage(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces, ImageLibrary images) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
        this.images = images;
    }

    public void execute(CampaignId campaign, AccountId who, PageId id) {
        var stage = scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        scribe.changeStage(
                stage,
                it -> it.showing(it.scene().filter(scene -> !scene.equals(id)))
                        .playing(it.session().filter(session -> !session.equals(id))));
        var touched = scribe.withTheOnesThatPointAt(campaign, id);
        var pictures = Stream.concat(
                        page.picture().filter(picture -> !page.kind().hasAFace()).stream(),
                        pieces.of(id).stream().flatMap(piece -> piece.picture().stream()))
                .toList();
        var inside = pages.inside(id);
        inside.forEach(child -> touched.add(child.id()));
        scribe.change(campaign, touched, () -> {
            inside.forEach(child -> goUp(page, child));
            pages.delete(id);
        });
        pictures.forEach(images::delete);
    }

    private void goUp(Page page, Page child) {
        var parent = page.parent()
                .filter(it ->
                        child.kind().canBeIn(scribe.page(page.campaign(), it).kind()));
        pages.save(child.in(parent, behindAll(child, parent)));
    }

    private int behindAll(Page page, Optional<PageId> parent) {
        return 1
                + pages.row(page.campaign(), page.kind(), parent).stream()
                        .mapToInt(Page::place)
                        .max()
                        .orElse(-1);
    }
}
