package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.Stage;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Deletes a page, with its pictures. What was inside it goes one step up, behind what was already there, and goes back in
 * if the page comes out of the trash.
 */
@UseCase
public class DeletePage {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final PieceRepositoryPort pieces;
    private final ImageLibrary images;
    private final Trash trash;

    DeletePage(Scribe scribe, PageRepositoryPort pages, PieceRepositoryPort pieces, ImageLibrary images, Trash trash) {
        this.scribe = scribe;
        this.pages = pages;
        this.pieces = pieces;
        this.images = images;
        this.trash = trash;
    }

    public void execute(CampaignId campaign, AccountId who, PageId id) {
        var stage = scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        trash.keeping(
                Discard.of(
                        campaign, who, Deletable.PAGE, id.value(), page.cover().title()),
                () -> delete(page, stage));
    }

    private void delete(Page page, Stage stage) {
        var campaign = page.campaign();
        var id = page.id();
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
