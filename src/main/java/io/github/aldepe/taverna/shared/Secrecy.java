package io.github.aldepe.taverna.shared;

/** Who gets to see what somebody has rolled. */
public enum Secrecy {
    EVERYBODY,
    /** Besides whoever rolls. Nobody else finds out that there has been a roll. */
    ONLY_DM,
    /** Whoever rolls sees the dice go by, and not what comes out. */
    BLIND
}
