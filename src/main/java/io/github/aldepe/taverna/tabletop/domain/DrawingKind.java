package io.github.aldepe.taverna.tabletop.domain;

/** Each one with how many points it can have. */
public enum DrawingKind {
    FREEHAND(2, 1000),
    LINE(2, 2),
    /** It can turn on the way. The point is at the end. */
    ARROW(2, 50),
    /** Two opposite corners. */
    RECTANGLE(2, 2),
    /** The centre, and any place on the edge. */
    CIRCLE(2, 2),
    POLYGON(3, 50),
    TEXT(1, 1);

    private final int fewest;
    private final int most;

    DrawingKind(int fewest, int most) {
        this.fewest = fewest;
        this.most = most;
    }

    boolean accepts(int points) {
        return points >= fewest && points <= most;
    }
}
