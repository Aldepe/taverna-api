package io.github.aldepe.taverna.rulebook;

/** Two dice of twenty instead of one, to keep the best or the worst. Both at once are neither. */
public enum Edge {
    NONE,
    ADVANTAGE,
    DISADVANTAGE;

    public Edge and(Edge other) {
        if (this == NONE || this == other) {
            return other;
        }
        return other == NONE ? this : NONE;
    }
}
