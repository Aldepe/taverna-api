package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.SeenCover.Backstage;
import java.util.List;
import java.util.Optional;

/** Turns a page into what somebody knows of it, both in the index and when it is open. */
final class Covers {

    private Covers() {}

    /** Only the pieces that are steps count, and only the ones that this person can see. */
    static SeenCover of(Page page, List<Piece> pieces, Viewer viewer, Shown shown) {
        var cover = page.cover();
        var steps = pieces.stream()
                .filter(piece -> piece.kind().isAStep() && piece.visibleTo(viewer))
                .toList();
        return new SeenCover(
                page.id(),
                page.kind(),
                viewer.dm() ? cover.title() : cover.titleForThePlayers(),
                page.picture(),
                cover.focus(),
                page.parent().filter(parent -> shown.to(viewer, parent)),
                cover.status().filter(status -> viewer.dm() || isForThePlayers(page.kind(), status)),
                cover.weather(),
                cover.heldOn(),
                (int) steps.stream().filter(Piece::done).count(),
                steps.size(),
                !viewer.dm() && !page.readers().everybody(),
                page.readers().since(),
                page.subject()
                        .flatMap(Subject::entry)
                        .filter(entry -> viewer.dm() || page.kind().showsItsSheet()),
                page.subject().flatMap(Subject::emblem),
                Optional.of(new Backstage(
                                cover.playersTitle(), cover.tags(), cover.map(), page.readers(), page.version()))
                        .filter(it -> viewer.dm()));
    }

    /** That a chapter is still a draft is a matter of the DM. */
    private static boolean isForThePlayers(PageKind kind, PageStatus status) {
        return kind == PageKind.QUEST || kind == PageKind.SESSION && status == PageStatus.DONE;
    }
}
