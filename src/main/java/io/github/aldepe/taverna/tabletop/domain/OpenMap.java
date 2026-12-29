package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;

/** A map in use. The DM can have any of them open, and the players only see the one that is on the table. */
public record OpenMap(BattleMap map, boolean onTable) {

    public OpenMap {
        Objects.requireNonNull(map, "map");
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
}
