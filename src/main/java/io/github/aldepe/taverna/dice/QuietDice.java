package io.github.aldepe.taverna.dice;

/** For what is rolled without making a show of it, such as the initiative of ten goblins. Nobody is told. */
public interface QuietDice {

    /** From 1 to the sides of the die. */
    int roll(int sides);
}
