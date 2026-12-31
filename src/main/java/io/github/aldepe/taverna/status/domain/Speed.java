package io.github.aldepe.taverna.status.domain;

/**
 * How long the answers take, in milliseconds.
 *
 * @param half what half of them took at most
 * @param most the same for 95 of each 100
 * @param slow and for 99 of each 100
 */
public record Speed(int answers, double half, double most, double slow) {

    public static final Speed NOBODY_ASKED = new Speed(0, 0, 0, 0);

    public Speed {
        if (answers < 0 || half < 0 || most < half || slow < most) {
            throw new IllegalArgumentException("The slowest answers cannot be faster than the others");
        }
    }
}
