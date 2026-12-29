package io.github.aldepe.taverna.campaigns;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;

/**
 * For the modules that keep something of a campaign or of the people in it. They are told inside the same transaction,
 * so either everything changes or nothing does.
 */
public interface CampaignChanges {

    default void joined(CampaignId campaign, AccountId account) {}

    /** They left, or somebody took them out. They are already out. */
    default void left(CampaignId campaign, AccountId account) {}

    /** What is in the database goes by itself. This is for everything else. */
    default void deleted(CampaignId campaign) {}
}
