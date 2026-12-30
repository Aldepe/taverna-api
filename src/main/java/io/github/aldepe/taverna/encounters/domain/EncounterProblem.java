package io.github.aldepe.taverna.encounters.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum EncounterProblem implements Reason {
    ENEMY_NOT_FOUND(Kind.NOT_FOUND, "There is no such enemy in this encounter."),
    ENEMY_NOT_VALID(
            Kind.NOT_ACCEPTABLE,
            "An enemy needs a name of up to 36 characters, there can be from 1 to 40, and their numbers have to make"
                    + " sense."),
    PARTY_NOT_VALID(Kind.NOT_ACCEPTABLE, "There can be from 1 to 12 characters, of a level from 1 to 20."),
    TOO_MANY_ENEMIES(Kind.CONFLICT, "An encounter can have up to 30 different enemies, and 100 in all."),
    WITHOUT_A_SHEET(Kind.CONFLICT, "This person does not have the numbers of any monster yet.");

    private final Kind kind;
    private final String explanation;

    EncounterProblem(Kind kind, String explanation) {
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
