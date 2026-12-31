package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Something drawn or written on a map. It does not change: it is there until somebody erases it. The witnesses are the ones
 * who know the places where all its points are, which depends on the fog. They are not saved.
 */
public record Drawing(
        DrawingId id,
        MapId map,
        Optional<AccountId> author,
        DrawingKind kind,
        List<Point> points,
        String words,
        Ink ink,
        boolean hidden,
        boolean byPlayer,
        Witnesses witnesses,
        Instant drawnAt) {

    public static final int MAX_WORDS_LENGTH = 120;

    public Drawing {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(ink, "ink");
        Objects.requireNonNull(witnesses, "witnesses");
        Objects.requireNonNull(drawnAt, "drawnAt");
        points = List.copyOf(points);
        if (!kind.accepts(points.size()) || kind != DrawingKind.TEXT && !words.isEmpty()) {
            throw new RefusedException(TabletopProblem.DRAWING_NOT_VALID);
        }
        if (kind == DrawingKind.TEXT) {
            words = Texts.name(words, MAX_WORDS_LENGTH, TabletopProblem.DRAWING_NOT_VALID);
        }
    }

    Drawing seenBy(Witnesses whoKnowsIt) {
        return new Drawing(id, map, author, kind, points, words, ink, hidden, byPlayer, whoKnowsIt, drawnAt);
    }

    /** A player cannot give anything away by drawing over the fog, so that is not covered. */
    public boolean visibleTo(Viewer viewer) {
        return viewer.dm() || !hidden && (byPlayer || witnesses.include(viewer.account()));
    }

    public boolean canBeErasedBy(Viewer viewer) {
        return viewer.dm() || author.filter(viewer.account()::equals).isPresent();
    }
}
