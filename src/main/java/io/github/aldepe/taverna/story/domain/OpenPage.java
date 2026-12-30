package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.SeenPiece.Backstage;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A page with everything that is needed to know what each one sees of it: its pieces, all the pages of
 * its kind in the order of the story, and who can read the ones that it points at or that these are in.
 */
public record OpenPage(Page page, List<Piece> pieces, Set<AccountId> guests, List<Page> alike, Shown shown) {

    public OpenPage {
        Objects.requireNonNull(page, "page");
        pieces = List.copyOf(pieces);
        guests = Set.copyOf(guests);
        alike = List.copyOf(alike);
        Objects.requireNonNull(shown, "shown");
    }

    public CampaignId campaign() {
        return page.campaign();
    }

    public PageId id() {
        return page.id();
    }

    /** Everything that is kept from the players is kept here and in {@link Story#seenBy}. */
    public Optional<SeenPage> seenBy(Viewer viewer) {
        if (!page.visibleTo(viewer)) {
            return Optional.empty();
        }
        return Optional.of(new SeenPage(
                Covers.of(page, pieces, viewer, shown),
                theOneBefore(viewer),
                pieces.stream()
                        .filter(piece -> piece.visibleTo(viewer))
                        .filter(piece -> piece.link()
                                .filter(link -> !shown.to(viewer, link))
                                .isEmpty())
                        .map(piece -> seenBy(viewer, piece))
                        .toList(),
                guests));
    }

    private SeenPiece seenBy(Viewer viewer, Piece piece) {
        var content = piece.content();
        return new SeenPiece(
                piece.id(),
                piece.kind(),
                content.title(),
                content.text().pointingOnlyAt(mentioned -> shown.to(viewer, mentioned)),
                piece.link(),
                piece.picture(),
                piece.done(),
                !viewer.dm() && !piece.readers().everybody(),
                piece.readers().since(),
                Optional.of(new Backstage(content.cue(), piece.readers(), piece.version()))
                        .filter(it -> viewer.dm()));
    }

    /**
     * Somebody who does not see all of them gets the one before among the ones that they see, and no gap. If they do not
     * know the chapter of a scene, for them it is loose, together with the others whose chapter they do not know.
     */
    private Optional<PageId> theOneBefore(Viewer viewer) {
        return alike.stream()
                .takeWhile(other -> !other.id().equals(id()))
                .filter(other ->
                        other.visibleTo(viewer) && whereIsIt(viewer, other).equals(whereIsIt(viewer, page)))
                .reduce((first, second) -> second)
                .map(Page::id);
    }

    private Optional<PageId> whereIsIt(Viewer viewer, Page it) {
        return it.parent().filter(parent -> shown.to(viewer, parent));
    }
}
