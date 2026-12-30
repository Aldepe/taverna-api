package io.github.aldepe.taverna.catalogue.domain;

/** Where the entries that nobody here has written come from. */
public enum EntrySource {
    /** The document that comes with the application. */
    SRD,
    /** dnd5eapi.co, for what is not in the document yet. */
    PUBLIC_API;

    /** Reading it does not bother anybody. */
    boolean isAtHand() {
        return this == SRD;
    }
}
