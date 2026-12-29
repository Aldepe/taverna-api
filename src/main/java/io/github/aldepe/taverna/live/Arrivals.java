package io.github.aldepe.taverna.live;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;

/** For the modules that want to know who comes. Somebody who comes back after a cut has come again. */
public interface Arrivals {
    void arrived(CampaignId campaign, AccountId account);
}
