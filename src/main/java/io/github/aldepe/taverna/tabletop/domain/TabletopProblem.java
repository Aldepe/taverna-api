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
    CREATURE_ALREADY_HERE(Kind.CONFLICT, "This creature already has a token on this map."),
    TOKEN_OWNER_NOT_FOUND(Kind.NOT_FOUND, "A token can only belong to somebody who is in the campaign."),
    NOT_YOUR_TOKEN(Kind.NOT_ALLOWED, "This token belongs to somebody else."),
    TOKEN_IN_ANOTHER_HAND(Kind.CONFLICT, "Somebody else has this token in the hand."),
    TOKEN_CHANGED(Kind.CONFLICT, "Somebody was quicker with this token."),
    NO_WAY_THERE(
            Kind.CONFLICT,
            "A player can only take their token to where they have been or can see, and not through a wall."),
    NUMBERS_NOT_VALID(
            Kind.NOT_ACCEPTABLE,
            "The armour class goes from 0 to 99, the bonus from -50 to 50 and the darkvision from 0 to 300 metres."),
    HEALTH_NOT_VALID(Kind.NOT_ACCEPTABLE, "The points go from 0 to 9999, and nobody has more than their maximum."),
    WITHOUT_HEALTH(Kind.CONFLICT, "Nobody has written down how many points this creature has."),
    STATE_NOT_VALID(Kind.NOT_ACCEPTABLE, "There is no such level, or it lasts too few rounds or too many."),
    NOTES_TOO_LONG(Kind.NOT_ACCEPTABLE, "The notes can have up to 4000 characters."),
    CHARACTER_NOT_FOUND(Kind.NOT_FOUND, "There is no such character, or somebody else plays with it."),
    ROLL_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not something to roll."),
    HAS_A_SHEET(Kind.CONFLICT, "Its numbers come from its sheet, and they are changed there."),
    POWER_NOT_VALID(Kind.NOT_ACCEPTABLE, "This creature cannot do that, or not so many times."),
    NO_COMBAT(Kind.NOT_FOUND, "There is no combat on this map."),
    NOT_FIGHTING(Kind.CONFLICT, "This creature is not in the combat."),
    NOT_YOUR_TURN(Kind.NOT_ALLOWED, "Only the DM can end the turn of somebody else."),
    INITIATIVE_NOT_VALID(Kind.NOT_ACCEPTABLE, "An initiative goes from -99 to 99."),
    INITIATIVE_WRITTEN(Kind.NOT_ALLOWED, "Once the combat has begun, only the DM corrects an initiative."),
    NOT_A_TIE(Kind.CONFLICT, "Only the ones who have the same initiative can change places."),
    PLAYERS_CANNOT_DRAW(Kind.NOT_ALLOWED, "The DM is not letting the players draw now."),
    DRAWING_NOT_VALID(Kind.NOT_ACCEPTABLE, "The drawing has too few points or too many, or its text is not right."),
    NOT_YOUR_DRAWING(Kind.NOT_ALLOWED, "Only its author and the DM can erase a drawing."),
    NO_FOG(Kind.CONFLICT, "There is no fog on this map."),
    NOT_IN_PIECES(Kind.CONFLICT, "The image of the map has to be cut in pieces before the fog can cover it."),
    AREA_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not a part of this map."),
    NOTHING_TO_SEE(Kind.NOT_FOUND, "There is nothing to see there, or not yet."),
    READER_NOT_FOUND(Kind.NOT_FOUND, "Only a player of the campaign can see something that the others do not."),
    WALL_NOT_VALID(Kind.NOT_ACCEPTABLE, "A wall goes from a place to another, and only the doors can be open."),
    WALL_NOT_FOUND(Kind.NOT_FOUND, "There is no such wall on this map."),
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
