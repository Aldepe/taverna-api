package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum HeroProblem implements Reason {
    HERO_NOT_FOUND(Kind.NOT_FOUND, "There is no such character, or it belongs to somebody else."),
    HERO_NOT_VALID(Kind.NOT_ACCEPTABLE, "One of the numbers, the names or the choices does not make sense."),
    HERO_CHANGED(Kind.CONFLICT, "It has changed somewhere else. Read it again first."),
    TEXT_TOO_LONG(Kind.NOT_ACCEPTABLE, "The text is too long."),
    TOO_MANY_HEROES(Kind.CONFLICT, "Nobody can have more characters in a campaign. Some have to be deleted first."),
    LEVEL_NOT_GRANTED(Kind.NOT_ALLOWED, "The DM has not said yet that this character goes up to that level."),
    NOTHING_LEFT(Kind.CONFLICT, "There is nothing left of that until a rest."),
    CANNOT_ROLL_THAT(Kind.NOT_ACCEPTABLE, "This character has nothing like that to roll."),
    ALREADY_IN_USE(Kind.CONFLICT, "That creature already has a sheet, or it is not a character."),
    BEAST_NOT_FOUND(Kind.NOT_FOUND, "There is no such animal in the books."),
    REQUEST_NOT_FOUND(Kind.NOT_FOUND, "Nobody has asked for that, or it is over.");

    private final Kind kind;
    private final String explanation;

    HeroProblem(Kind kind, String explanation) {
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
