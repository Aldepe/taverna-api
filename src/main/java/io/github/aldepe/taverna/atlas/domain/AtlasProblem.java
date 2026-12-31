package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.Reason;

public enum AtlasProblem implements Reason {
    WORLD_MAP_NOT_FOUND(Kind.NOT_FOUND, "The campaign has no such map of the world."),
    WORLD_MAP_NAME_NOT_VALID(Kind.NOT_ACCEPTABLE, "The name of a map needs between 1 and 80 characters."),
    WORLD_MAP_CHANGED(Kind.CONFLICT, "Somebody has changed the map since it was opened."),
    TOO_MANY_WORLD_MAPS(Kind.CONFLICT, "There is no room for more maps of the world in this campaign."),
    KILOMETRES_NOT_VALID(Kind.NOT_ACCEPTABLE, "From side to side there are more than 0 and up to 100000 kilometres."),
    SPOT_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not a place on a map."),
    PIN_NOT_VALID(Kind.NOT_ACCEPTABLE, "The size goes from 1 to 3, and nothing turns more than 90 degrees."),
    PIN_NOT_FOUND(Kind.NOT_FOUND, "That place is not on this map."),
    TOO_MANY_PINS(Kind.CONFLICT, "There is no room for more places on this map."),
    ROUTE_NOT_VALID(Kind.NOT_ACCEPTABLE, "A route goes from a place to another one, with up to 200 bends."),
    ROUTE_NOT_FOUND(Kind.NOT_FOUND, "There is no such route on this map."),
    TOO_MANY_ROUTES(Kind.CONFLICT, "There is no room for more routes on this map."),
    WAY_NOT_VALID(Kind.CONFLICT, "These routes do not go one after the other from where the group is."),
    REACH_NOT_VALID(Kind.NOT_ACCEPTABLE, "Nobody sees that far."),
    LANDS_NOT_VALID(Kind.NOT_ACCEPTABLE, "That is not a part of this map."),
    NOTHING_COVERS_IT(Kind.CONFLICT, "Nothing covers this map."),
    WORLD_MAP_NOT_IN_PIECES(Kind.CONFLICT, "Before covering the map, its image has to be cut in pieces."),
    LAND_NOT_KNOWN(Kind.NOT_FOUND, "Nobody has seen anything there.");

    private final Kind kind;
    private final String explanation;

    AtlasProblem(Kind kind, String explanation) {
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
