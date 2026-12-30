package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.stream.Stream;

/** A page where another one comes out: there is a link to it, or its name is in a text. */
public record Mention(PageId from, PageId to) {

    /** Only the ones that this person can read. The shown ones are all the pages that are mentioned or that mention. */
    public static List<Mention> seenBy(Viewer viewer, List<Piece> pieces, Shown shown) {
        return pieces.stream()
                .filter(piece -> piece.visibleTo(viewer) && shown.to(viewer, piece.page()))
                .flatMap(piece -> pointedAtBy(piece)
                        .filter(page -> !page.equals(piece.page()) && shown.has(page) && shown.to(viewer, page))
                        .map(page -> new Mention(piece.page(), page)))
                .distinct()
                .toList();
    }

    public static Stream<PageId> pointedAtBy(Piece piece) {
        return Stream.concat(piece.link().stream(), piece.content().text().mentions().stream());
    }
}
