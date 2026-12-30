package io.github.aldepe.taverna.rulebook;

/** How an attack has gone. */
public enum Outcome {
    CRITICAL,
    HIT,
    MISS,
    /** A 1 misses, whatever is added to it. */
    FUMBLE;

    private static final int WORST = 1;

    /** A natural that is good enough hits anybody. */
    public static Outcome of(int natural, int total, int armorClass, int criticalFrom) {
        if (natural >= criticalFrom) {
            return CRITICAL;
        }
        if (natural == WORST) {
            return FUMBLE;
        }
        return total >= armorClass ? HIT : MISS;
    }
}
