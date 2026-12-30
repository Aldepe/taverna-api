package io.github.aldepe.taverna.catalogue.domain;

/** Where the entries that nobody here has written come from. */
public enum EntrySource {
    /** The document that comes with the application. */
    SRD,
    /** The one of the rules of 2014, which also comes with it. It only has what was left out of the new one. */
    SRD_2014,
    /** dnd5eapi.co, for what is not in the document yet. */
    PUBLIC_API,
    /** The books with an open licence that open5e.com has. Each DM chooses which ones they want. */
    OPEN5E;

    /** Reading it does not bother anybody. */
    boolean isAtHand() {
        return this == SRD || this == SRD_2014;
    }
}
