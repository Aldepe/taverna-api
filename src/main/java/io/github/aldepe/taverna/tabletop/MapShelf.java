package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;

/** For the modules that point at the maps of a campaign. */
public interface MapShelf {

    /** Refuses when the campaign has no such map. */
    void check(CampaignId campaign, MapId map);
}
