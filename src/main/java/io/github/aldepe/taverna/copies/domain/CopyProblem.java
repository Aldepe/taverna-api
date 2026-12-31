package io.github.aldepe.taverna.copies.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum CopyProblem implements Reason {
    COPIES_NOT_POSSIBLE(Kind.CONFLICT, "This Taverna has not been opened with its scripts, so it cannot make copies."),
    ALREADY_COPYING(Kind.CONFLICT, "A copy is already being made."),
    COPY_NOT_FOUND(Kind.NOT_FOUND, "There is no such copy, or that campaign is not in it.");

    private final Kind kind;
    private final String explanation;

    CopyProblem(Kind kind, String explanation) {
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
