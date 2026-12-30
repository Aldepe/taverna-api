package io.github.aldepe.taverna.rulebook;

/** What somebody rolls for. */
public enum RollKind {
    /** Only some dice, for whatever they want. */
    FREE,
    ABILITY,
    SKILL,
    SAVE,
    INITIATIVE,
    /** To see whether somebody who has fallen gets up again. */
    DEATH,
    ATTACK,
    DAMAGE,
    HEALING,
    /** Points that are lost before the others. */
    TEMPORARY,
    /** What somebody gets back when they rest. */
    HIT_DIE,
    /** Anything else that a feature says. */
    EFFECT
}
