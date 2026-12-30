package io.github.aldepe.taverna.rulebook;

/** How much of the damage gets to somebody in the end. */
public enum Portion {
    ALL,
    HALF,
    NOTHING;

    /** As always in the rules, it is rounded down. */
    public int of(int amount) {
        return switch (this) {
            case ALL -> amount;
            case HALF -> amount / 2;
            case NOTHING -> 0;
        };
    }
}
