package io.github.aldepe.taverna.tabletop.domain;

/** What keeps a creature in the campaign when it is on no map and nobody plays with it. */
public enum Bond {
    /** Nothing, as with a monster. It goes with its last token. */
    NONE,
    /** It goes with a character. */
    COMPANION,
    /** It has a sheet, and its numbers come from there. */
    SHEET
}
