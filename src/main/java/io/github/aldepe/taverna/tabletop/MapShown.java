package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.CampaignId;

/**
 * For the modules that can have something in front of the map. The DM wants everybody to look at it now. They are told
 * inside the same transaction, also when it was already on the table.
 */
public interface MapShown {
    void shown(CampaignId campaign);
}
