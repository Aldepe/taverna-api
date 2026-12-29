package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** What a campaign has in front of it: the map where everybody is playing, if there is one, and what is allowed. */
public record GameTable(CampaignId campaign, Optional<MapId> map, boolean playersDraw, long stamp) {

    public GameTable {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(map, "map");
    }

    /** How it is before anybody puts anything on it. */
    public static GameTable empty(CampaignId campaign) {
        return new GameTable(campaign, Optional.empty(), true, 0);
    }

    public GameTable showing(Optional<MapId> newMap) {
        return new GameTable(campaign, newMap, playersDraw, stamp);
    }

    public GameTable lettingPlayersDraw(boolean allowed) {
        return new GameTable(campaign, map, allowed, stamp);
    }

    /**
     * Each change has a stamp that is bigger than the last one. It follows the clock and does not count one by one,
     * because the players would notice the missing number of a change that they are not told about.
     */
    public GameTable changedAt(Instant now) {
        return new GameTable(campaign, map, playersDraw, Math.max(stamp + 1, now.toEpochMilli()));
    }

    public boolean shows(MapId id) {
        return map.filter(id::equals).isPresent();
    }
}
