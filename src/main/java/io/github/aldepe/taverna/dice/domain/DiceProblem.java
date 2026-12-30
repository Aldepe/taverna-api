package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum DiceProblem implements Reason {
    FORMULA_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not something to roll, or it has too many dice."),
    ROLL_NOT_VALID(Kind.NOT_ACCEPTABLE, "Somebody else has already rolled this one, or it says too much."),
    BY_HAND_NOT_VALID(Kind.NOT_ACCEPTABLE, "Those dice cannot add up to that."),
    ONLY_THE_DM_HIDES(Kind.NOT_ALLOWED, "Only the DM rolls in secret.");

    private final Kind kind;
    private final String explanation;

    DiceProblem(Kind kind, String explanation) {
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
