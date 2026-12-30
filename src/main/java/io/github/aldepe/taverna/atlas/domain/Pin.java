package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.Objects;

/**
 * A place of the story, on a map. What it is called and what happens there is in its page. The size goes from 1 to 3, and
 * the name of a region can be turned some degrees, to follow a coast.
 */
public record Pin(PageId place, Spot at, Mark mark, int size, int turn) {

    private static final int BIGGEST = 3;
    private static final int UPRIGHT = 90;

    public Pin {
        Objects.requireNonNull(place, "place");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(mark, "mark");
        if (size < 1 || size > BIGGEST || Math.abs(turn) > UPRIGHT) {
            throw new RefusedException(AtlasProblem.PIN_NOT_VALID);
        }
    }
}
