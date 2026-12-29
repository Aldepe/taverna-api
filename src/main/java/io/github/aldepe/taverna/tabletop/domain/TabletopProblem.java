package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum TabletopProblem implements Reason {
    MAP_NOT_FOUND(Kind.NOT_FOUND, "There is no such map, or it is not on the table."),
    MAP_NAME_NOT_VALID(Kind.NOT_ACCEPTABLE, "The name of a map needs between 1 and 80 characters."),
    MAP_CHANGED(Kind.CONFLICT, "Somebody has changed the map since it was opened."),
    GRID_NOT_VALID(Kind.NOT_ACCEPTABLE, "The squares are too small or too big for the map."),
    PLACE_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not a place on a map."),
    TOKEN_NOT_FOUND(Kind.NOT_FOUND, "There is no such token on this map."),
    TOKEN_NOT_VALID(
            Kind.NOT_ACCEPTABLE,
            "A token needs a name of up to 40 characters, and takes up half a square or between 1 and 10."),
    TOKEN_OWNER_NOT_FOUND(Kind.NOT_FOUND, "A token can only belong to somebody who is in the campaign."),
    NOT_YOUR_TOKEN(Kind.NOT_ALLOWED, "This token belongs to somebody else."),
    TOKEN_IN_ANOTHER_HAND(Kind.CONFLICT, "Somebody else has this token in the hand."),
    TOKEN_CHANGED(Kind.CONFLICT, "Somebody was quicker with this token."),
    PLAYERS_CANNOT_DRAW(Kind.NOT_ALLOWED, "The DM is not letting the players draw now."),
    DRAWING_NOT_VALID(Kind.NOT_ACCEPTABLE, "The drawing has too few points or too many, or its text is not right."),
    NOT_YOUR_DRAWING(Kind.NOT_ALLOWED, "Only its author and the DM can erase a drawing."),
    TOO_MANY_THINGS(Kind.CONFLICT, "There is no room for more. Something has to be taken away first.");

    private final Kind kind;
    private final String explanation;

    TabletopProblem(Kind kind, String explanation) {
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
