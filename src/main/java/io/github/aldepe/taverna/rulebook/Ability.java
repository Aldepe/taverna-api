package io.github.aldepe.taverna.rulebook;

/** The six of the rules, in their order. */
public enum Ability {
    STRENGTH,
    DEXTERITY,
    CONSTITUTION,
    INTELLIGENCE,
    WISDOM,
    CHARISMA;

    private static final int USUAL = 10;

    /** What a score adds to everything that uses it, or takes away from it. */
    public static int modifier(int score) {
        return Math.floorDiv(score - USUAL, 2);
    }
}
