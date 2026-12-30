package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;
import java.util.Optional;

/** A map in use. The DM can have any of them open, and the players only see the one that is on the table. */
public record OpenMap(BattleMap map, boolean onTable, Optional<Fog> fog) {

    public OpenMap {
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(fog, "fog");
    }

    public OpenMap under(Optional<Fog> newFog) {
        return new OpenMap(map, onTable, newFog);
    }

    public CampaignId campaign() {
        return map.campaign();
    }

    public MapId id() {
        return map.id();
    }

    public boolean visibleTo(Viewer viewer) {
        return onTable || viewer.dm();
    }

    /** With whoever sees it there. */
    public Token place(Token token, Point at) {
        var place = map.inside(at);
        return token.at(place, fog.map(it -> it.at(place)).orElse(Witnesses.EVERYBODY));
    }

    public Drawing place(Drawing drawing) {
        return drawing.seenBy(fog.map(it -> it.whoKnows(drawing.points())).orElse(Witnesses.EVERYBODY));
    }
}
