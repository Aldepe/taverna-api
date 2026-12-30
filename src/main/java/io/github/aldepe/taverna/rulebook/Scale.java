package io.github.aldepe.taverna.rulebook;

/** Whoever has a feature, as far as its numbers depend on them. */
public interface Scale {

    /** The one of the class that gives it, or the one of the character when it does not come from a class. */
    int level();

    int proficiency();

    int modifier(Ability ability);

    /** What the table of the class says for this level: "3", "+2", "1d8" or "+4,5 m". Empty when there is no such column. */
    String column(String name);
}
