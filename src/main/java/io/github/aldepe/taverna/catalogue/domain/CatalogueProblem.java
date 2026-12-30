package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum CatalogueProblem implements Reason {
    ENTRY_NOT_FOUND(Kind.NOT_FOUND, "There is nothing like that in the catalogue, or it is not for whoever is asking."),
    ENTRY_NOT_YOURS(Kind.NOT_ALLOWED, "What comes from a book is never changed. Make a copy of it first."),
    ENTRY_CHANGED(Kind.CONFLICT, "It has changed in another window. Read it again first."),
    ENTRY_NOT_VALID(Kind.NOT_ACCEPTABLE, "One of its numbers or its names does not make sense."),
    TEXT_TOO_LONG(Kind.NOT_ACCEPTABLE, "The text is too long."),
    TOO_MANY_ENTRIES(Kind.CONFLICT, "Nobody can have more things of their own. Some have to be deleted first."),
    ENTRY_IN_USE(Kind.CONFLICT, "A character is using it. It has to choose something else first."),
    BOOK_NOT_FOUND(Kind.NOT_FOUND, "There is no such book."),
    ALREADY_UPDATING(Kind.CONFLICT, "The catalogue is already looking for what is new, or it has just done it."),
    NOBODY_TO_ASK(Kind.UNAVAILABLE, "This server has been told not to ask the public API.");

    private final Kind kind;
    private final String explanation;

    CatalogueProblem(Kind kind, String explanation) {
        this.kind = kind;
        this.explanation = explanation;
    }

    @Override
    public Kind kind() {
        return kind;
    }

    @Override
    public String explanation() {
        return explanation;
    }
}
