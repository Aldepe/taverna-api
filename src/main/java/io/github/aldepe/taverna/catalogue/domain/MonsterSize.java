package io.github.aldepe.taverna.catalogue.domain;

public enum MonsterSize {
    TINY(0.5),
    SMALL(1),
    MEDIUM(1),
    LARGE(2),
    HUGE(3),
    GARGANTUAN(4);

    private final double squares;

    MonsterSize(double squares) {
        this.squares = squares;
    }

    /** How many it takes up on each side. */
    public double squares() {
        return squares;
    }
}
