package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;

/** A piece on a map. The place is the one of its centre, and the size is how many squares it takes up on each side. */
public record Token(
        TokenId id,
        MapId map,
        String name,
        Optional<ImageId> image,
        Point at,
        double size,
        int rotation,
        Optional<AccountId> owner,
        boolean hidden,
        int version) {

    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_SIZE = 10;

    private static final double TINY = 0.5;
    private static final int FULL_TURN = 360;

    public Token {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(owner, "owner");
        name = Texts.name(name, MAX_NAME_LENGTH, TabletopProblem.TOKEN_NOT_VALID);
        if (size != TINY && !(size >= 1 && size <= MAX_SIZE && size == Math.rint(size))) {
            throw new RefusedException(TabletopProblem.TOKEN_NOT_VALID);
        }
        rotation = Math.floorMod(rotation, FULL_TURN);
    }

    public Token movedTo(Point place) {
        return new Token(id, map, name, image, place, size, rotation, owner, hidden, version);
    }

    public Token turnedTo(int degrees) {
        return new Token(id, map, name, image, at, size, degrees, owner, hidden, version);
    }

    public Token edited(
            String newName,
            Optional<ImageId> newImage,
            double newSize,
            Optional<AccountId> newOwner,
            boolean nowHidden) {
        return new Token(id, map, newName, newImage, at, newSize, rotation, newOwner, nowHidden, version);
    }

    public Token withoutOwner() {
        return new Token(id, map, name, image, at, size, rotation, Optional.empty(), hidden, version);
    }

    /** Whoever plays with a hidden token still sees it: it is the others who do not know where it is. */
    public boolean visibleTo(Viewer viewer) {
        return !hidden || obeys(viewer);
    }

    public boolean obeys(Viewer viewer) {
        return viewer.dm() || owner.filter(viewer.account()::equals).isPresent();
    }
}
