package io.github.aldepe.taverna.tabletop.application;

public interface DicePort {

    /** From 1 to 20. */
    int d20();

    /** From 1 to 6. */
    int d6();
}
