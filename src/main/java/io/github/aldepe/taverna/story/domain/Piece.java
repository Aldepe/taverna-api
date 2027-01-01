package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;
import java.util.Optional;

/**
 * A part of a page, with its own readers. In a goal and in a task, being done is what it says. In the link of a session,
 * that the scene has been played. The version only changes with what is written.
 */
public record Piece(
        PieceId id,
        PageId page,
        PieceKind kind,
        Content content,
        Optional<PageId> link,
        Optional<ImageId> picture,
        boolean done,
        Readers readers,
        int place,
        int version) {

    private static final int BEGINNING = 60;

    public Piece {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(content, "content");
        if ((kind == PieceKind.LINK) != link.isPresent() || (kind == PieceKind.PICTURE) != picture.isPresent()) {
            throw new RefusedException(StoryProblem.PIECE_NOT_VALID);
        }
        if (!kind.canBeShown() && !readers.equals(Readers.NOBODY)) {
            throw new RefusedException(StoryProblem.NEVER_SHOWN);
        }
    }

    public Piece written(Content newContent) {
        return new Piece(id, page, kind, newContent, link, picture, done, readers, place, version + 1);
    }

    public Piece done(boolean now) {
        return new Piece(id, page, kind, content, link, picture, now, readers, place, version);
    }

    public Piece shownTo(Readers newReaders) {
        return new Piece(id, page, kind, content, link, picture, done, newReaders, place, version);
    }

    public Piece at(int newPlace) {
        return new Piece(id, page, kind, content, link, picture, done, readers, newPlace, version);
    }

    /** Its title, or how it begins, behind the one of its page. */
    public String nameIn(String pageTitle) {
        var name = content.title().isEmpty() ? content.text().beginning(BEGINNING) : content.title();
        return name.isEmpty() ? pageTitle : pageTitle + " · " + name;
    }

    /** Whoever sees it has to see the page too, and that is not known here. */
    public boolean visibleTo(Viewer viewer) {
        return viewer.dm() || isShownTo(viewer.account());
    }

    private boolean isShownTo(AccountId player) {
        return kind.canBeShown() && readers.include(player);
    }
}
