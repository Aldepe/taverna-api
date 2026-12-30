package io.github.aldepe.taverna.catalogue.domain;

public enum RuleFamily {
    CONDITION,
    ACTION,
    GLOSSARY,
    /** How to play, from throwing a die to the end of a combat. */
    PLAY,
    WEAPON,
    /** Traps, poisons, diseases, and everything else that can kill somebody. */
    DANGER,
    /** What all the magic items have in common. */
    MAGIC,
    PRICE
}
