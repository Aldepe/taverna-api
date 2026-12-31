package io.github.aldepe.taverna.campaigns;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;

/** Keeps for some time the campaigns that somebody deletes. Another module knows how. */
public interface CampaignTrash {
    void keeping(CampaignId campaign, AccountId who, String name, Runnable deletion);
}
